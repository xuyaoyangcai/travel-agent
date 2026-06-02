#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Ragas 评估脚本
优先使用 Ragas 库；Ragas 不可用时通过 LLM (DeepSeek) 进行语义评分；LLM 也不可用时使用启发式评分。
用法: python ragas_evaluate.py --input "用户问题" --output "Agent输出" [--expected_destination "苏州"] [--expected_days 3]
输出: JSON {"faithfulness": float|None, "relevancy": float|None, "feedback": "..."}
"""

import argparse
import json
import os
import sys
import traceback
import re
import warnings
warnings.filterwarnings('ignore', category=DeprecationWarning)

# 强制 stdout 为 UTF-8，解决 Windows 下 Python 管道输出 GBK → Java UTF-8 读乱码
if hasattr(sys.stdout, 'reconfigure'):
    sys.stdout.reconfigure(encoding='utf-8', errors='replace')
elif hasattr(sys.stdout, 'buffer'):
    sys.stdout = open(sys.stdout.fileno(), mode='w', encoding='utf-8', buffering=1, closefd=False)


# ============================================================
# 1. Ragas 库评估（最优先，使用 DeepSeek 作为评估 LLM）
# ============================================================

def _get_eval_api_key():
    """获取 API Key：优先命令行 --api_key，其次环境变量，再次从 application.yml 类配置中查找"""
    for i, a in enumerate(sys.argv):
        if a == '--api_key' and i + 1 < len(sys.argv):
            return sys.argv[i + 1]
    return os.environ.get('DEEPSEEK_API_KEY', '')


def try_ragas_eval(input_query, output, expected_destination, expected_days):
    """使用 Ragas Faithfulness 指标（ragas 0.4.x 旧版 metric + DeepSeek LLM）。
    注意：ragas 0.4.x collections.Faithfulness 是 BaseMetric 子类，不兼容 evaluate()；
    因此使用 still-active ragas.metrics.faithfulness (Metric 子类)。
    relevancy 需要 embeddings 模型，HuggingFace 在国内可能不可用，由 LLM fallback 计算。
    """
    try:
        from ragas import evaluate, EvaluationDataset
        from ragas.metrics import faithfulness as faithfulness_metric
        from openai import OpenAI

        api_key = _get_eval_api_key()
        if not api_key:
            return None, None, '未提供 API Key，无法创建评估 LLM'

        # LLM: DeepSeek（OpenAI 兼容接口）
        client = OpenAI(api_key=api_key, base_url='https://api.deepseek.com/v1')
        from ragas.llms import llm_factory
        eval_llm = llm_factory('deepseek-chat', client=client)

        context = f'目的地: {expected_destination or "未知"}, 天数: {expected_days or 3}'
        ground_truth = f'旅行目的地为{expected_destination or "待确定"}, 预计{expected_days or 3}天行程'

        # ragas 0.4.x 列名: user_input, response, retrieved_contexts, reference
        ds = EvaluationDataset.from_list([{
            'user_input': input_query,
            'response': output,
            'retrieved_contexts': [context],
            'reference': ground_truth
        }])

        result = evaluate(ds, metrics=[faithfulness_metric], llm=eval_llm)

        faith = _extract_ragas_score(result, 'faithfulness')
        # relevancy 由 LLM 路径计算
        relev = None

        parts = []
        if faith is not None:
            parts.append(f'Faithfulness={faith:.4f}')
        feedback = 'Ragas · ' + '; '.join(parts) if parts else 'Ragas 评估完成'

        return faith, relev, feedback

    except ImportError as e:
        return None, None, f'Ragas 依赖缺失: {str(e)}'
    except Exception as e:
        return None, None, f'Ragas 异常: {str(e)}'


def _extract_ragas_score(result, key):
    try:
        val = result[key]
    except (KeyError, IndexError, TypeError):
        return None
    if val is None:
        return None
    try:
        return float(val)
    except (TypeError, ValueError):
        try:
            items = list(val)
            return float(items[0]) if items else None
        except (TypeError, IndexError):
            return None


# ============================================================
# 2. LLM 语义评分（Ragas 不可用时）
# ============================================================

def try_llm_eval(input_query, output, expected_destination, expected_days):
    api_key = os.environ.get('DEEPSEEK_API_KEY', '')
    if not api_key:
        # 尝试从 sys.argv 传入
        for i, a in enumerate(sys.argv):
            if a == '--api_key' and i + 1 < len(sys.argv):
                api_key = sys.argv[i + 1]
                break
    if not api_key:
        return None, None, None

    prompt = _build_eval_prompt(input_query, output, expected_destination, expected_days)

    try:
        import urllib.request

        body = json.dumps({
            'model': 'deepseek-chat',
            'temperature': 0.0,
            'stream': False,
            'messages': [
                {'role': 'system', 'content': '你是一名专业的AI评估专家。请严格按JSON格式返回评估结果，只返回JSON对象。'},
                {'role': 'user', 'content': prompt}
            ]
        }).encode('utf-8')

        req = urllib.request.Request(
            'https://api.deepseek.com/chat/completions',
            data=body,
            headers={
                'Content-Type': 'application/json',
                'Authorization': f'Bearer {api_key}'
            }
        )

        with urllib.request.urlopen(req, timeout=20) as resp:
            data = json.loads(resp.read().decode('utf-8'))
            content = data['choices'][0]['message']['content'].strip()

        # 解析 JSON
        parsed = json.loads(_extract_json(content))
        faith = max(0.0, min(1.0, float(parsed.get('faithfulness', 0.5))))
        relev = max(0.0, min(1.0, float(parsed.get('relevancy', 0.5))))
        reason = parsed.get('reason', '')
        feedback = f'LLM评分 · Faithfulness={faith:.4f} Relevancy={relev:.4f}' + (f' · {reason}' if reason else '')
        return faith, relev, feedback

    except Exception as e:
        return None, None, f'LLM评分异常: {str(e)}'


def _extract_json(text):
    # 尝试提取 {...} 部分
    m = re.search(r'\{[^{}]*\}', text, re.DOTALL)
    return m.group(0) if m else text


def _build_eval_prompt(input_query, output, expected_destination, expected_days):
    dest_info = f'预期目的地: {expected_destination}' if expected_destination else '目的地: 未指定'
    days_info = f'预期天数: {expected_days}' if expected_days else '天数: 未指定'

    return f"""请评估以下旅行规划Agent的输出质量，给出两个分数（0.0-1.0）：

【用户输入】
{input_query}

【Agent输出】
{output[:3000]}

【预期基准】
{dest_info}
{days_info}

【评分标准】
1. faithfulness（忠实度）：Agent输出是否忠实于工具返回的信息和用户需求？是否编造了不存在的具体数据（如精确票价、虚构景点）？是否忽略了用户的关键约束？
2. relevancy（相关性）：输出是否紧扣用户的旅行需求和约束条件？是否包含了不相关或冗余的信息？结构是否清晰实用？

请仅返回JSON对象，格式：
{{"faithfulness": 0.XX, "relevancy": 0.XX, "reason": "简要说明扣分/加分原因(30字内)"}}"""


# ============================================================
# 3. 启发式评分（兜底，含内容级变化）
# ============================================================

def heuristic_faithfulness(output, expected_destination):
    if not output or not output.strip():
        return 0.0

    output_lower = output.lower()
    score = 0.35  # 基础分（有输出就给分）

    # 目的地匹配
    if expected_destination and expected_destination in output:
        score += 0.18
    else:
        score -= 0.05  # 没提目的地扣分

    # 结构化程度
    struct_score = 0
    day_pattern = re.findall(r'(day\s*\d+|第\s*\d+\s*天)', output_lower)
    struct_score += min(len(day_pattern), 6) * 0.025  # 每天+0.025

    markers = ['上午', '下午', '晚上', '交通', '住宿', '餐饮', '建议', '提示', '备选', '风险']
    found = sum(1 for m in markers if m in output)
    struct_score += min(found, 8) * 0.015

    score += struct_score

    # 内容充实度
    clean = re.sub(r'[#*\-\s]', '', output)
    if len(clean) >= 200:
        score += 0.06
    if len(clean) >= 600:
        score += 0.08
    if len(clean) >= 1200:
        score += 0.06

    # 具体性检查（有具体地名/时间/建议加分）
    specific_patterns = ['地铁', '公交', '打车', '门票', '预约', '开放时间', '分钟', '米', '公里']
    specific_count = sum(1 for p in specific_patterns if p in output)
    score += min(specific_count, 6) * 0.018

    # 扣分项：编造嫌疑（有精确数字但可能不实）
    suspicious = len(re.findall(r'\d{2,}\s*元', output))  # 具体价格
    if suspicious >= 3:
        score -= 0.05

    return round(max(0.05, min(1.0, score)), 4)


def heuristic_relevancy(output, expected_destination, expected_days):
    if not output or not output.strip():
        return 0.0

    output_lower = output.lower()
    score = 0.30

    # 天数引用检查
    if expected_days and expected_days > 0:
        days_found = 0
        for d in range(1, expected_days + 1):
            if re.search(rf'day\s*{d}\b', output_lower) or f'第{d}天' in output:
                days_found += 1
        if days_found > 0:
            score += min(days_found / expected_days, 1.0) * 0.22

    # 目的地相关性
    if expected_destination and expected_destination in output:
        score += 0.15

    # 去重检查（是否重复啰嗦）
    lines = [l.strip() for l in output.split('\n') if l.strip()]
    if len(lines) >= 8:
        unique_ratio = len(set(lines)) / len(lines)
        score += unique_ratio * 0.1

    # 结构合理性
    has_header = bool(re.search(r'^#{1,3}\s', output, re.MULTILINE))
    has_list = bool(re.search(r'^[\-\*\d+]\.?\s', output, re.MULTILINE))
    if has_header:
        score += 0.08
    if has_list:
        score += 0.07

    # 是否直接回应用户的特定需求
    if '园林' in output:
        garden_count = len(re.findall(r'(拙政园|狮子林|留园|网师园|沧浪亭|退思园|环秀山庄|艺圃|耦园|怡园)', output))
        score += min(garden_count, 6) * 0.018

    return round(max(0.05, min(1.0, score)), 4)


# ============================================================
# 主入口
# ============================================================

def main():
    parser = argparse.ArgumentParser(description='Ragas 评估脚本')
    parser.add_argument('--input', type=str, required=True, help='用户输入问题')
    parser.add_argument('--output', type=str, required=True, help='Agent 输出规划')
    parser.add_argument('--expected_destination', type=str, default='', help='预期目的地')
    parser.add_argument('--expected_days', type=int, default=0, help='预期天数')
    parser.add_argument('--api_key', type=str, default='', help='DeepSeek API Key（可选）')

    args = parser.parse_args()

    result = {
        'faithfulness': None,
        'relevancy': None,
        'feedback': ''
    }

    try:
        faith, relev, feedback = None, None, None
        source_parts = []

        # 策略 1: LLM 语义评分（主评估器，同时评估 faithfulness 和 relevancy）
        # 注：ragas Faithfulness 需要丰富的 retrieved_contexts（RAG 文档块），
        # 旅行 Agent 的输出包含大量上下文外信息（景点、活动），会导致 Ragas 误判为不忠实。
        # 因此 LLM 语义评估更适合旅行规划场景。
        if args.api_key:
            os.environ['DEEPSEEK_API_KEY'] = args.api_key
        llm_faith, llm_relev, llm_fb = try_llm_eval(
            args.input, args.output,
            args.expected_destination, args.expected_days
        )
        if llm_faith is not None:
            faith = llm_faith
            source_parts.append('LLM')
        if llm_relev is not None:
            relev = llm_relev
            if 'LLM' not in source_parts:
                source_parts.append('LLM')
        if llm_fb:
            feedback = llm_fb

        # 策略 2: Ragas Faithfulness 作为参考（不覆盖 LLM 分数，仅用作交叉验证）
        if faith is not None:
            ragas_faith, _, ragas_fb = try_ragas_eval(
                args.input, args.output,
                args.expected_destination, args.expected_days
            )
            if ragas_faith is not None and ragas_fb:
                # Ragas 结果仅追加到 feedback 作为参考信息
                feedback = (feedback or '') + f'; Ragas参考Faithfulness={ragas_faith:.4f}'
                source_parts.append('Ragas')

        # 策略 3: 启发式兜底（LLM 不可用时）
        if faith is None:
            faith = heuristic_faithfulness(args.output, args.expected_destination)
            source_parts.append('Heuristic')
            feedback = '启发式评分（请设置 DEEPSEEK_API_KEY 以启用 LLM 评估）'
        if relev is None:
            relev = heuristic_relevancy(args.output, args.expected_destination, args.expected_days)
            if 'Heuristic' not in source_parts:
                source_parts.append('Heuristic')
                feedback = '启发式评分（请设置 DEEPSEEK_API_KEY 以启用 LLM 评估）'

        source_label = '+'.join(source_parts) if source_parts else 'Unknown'

        result['faithfulness'] = round(max(0.0, min(1.0, faith)), 4)
        result['relevancy'] = round(max(0.0, min(1.0, relev)), 4)
        result['feedback'] = f'[{source_label}] {feedback}' if feedback else f'[{source_label}] 评估完成'

    except Exception as e:
        result['faithfulness'] = None
        result['relevancy'] = None
        result['feedback'] = f'评估异常: {str(e)}\n{traceback.format_exc()[-300:]}'

    json.dump(result, sys.stdout, ensure_ascii=True, default=str)
    sys.stdout.flush()


if __name__ == '__main__':
    main()
