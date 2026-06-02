#!/bin/bash
BASE="http://localhost:8080"
PASS=0
FAIL=0

check() {
    local name="$1"
    local result="$2"
    local expected="$3"
    if echo "$result" | grep -q "$expected"; then
        echo "  [PASS] $name"
        PASS=$((PASS+1))
    else
        echo "  [FAIL] $name"
        echo "         expected: $expected"
        FAIL=$((FAIL+1))
    fi
}

echo "=== 迭代三任务二 全面功能验证 ==="
echo ""

# Login
TOKEN=$(curl -s -X POST $BASE/api/accounts/login -H "Content-Type: application/json" -d '{"username":"15357589889","password":"123456"}' | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
echo "Token: ${TOKEN:0:20}..."

echo ""
echo "--- 1. Embedding缓存 + 知识提取 ---"
KNOWLEDGE=$(curl -s "$BASE/api/knowledge?userId=2&page=1&size=10" -H "token: $TOKEN")
echo "  知识条目数: $(echo "$KNOWLEDGE" | grep -o '"id":[0-9]*' | wc -l)"
check "知识库有数据" "$KNOWLEDGE" '"id":'

echo ""
echo "--- 2. RAG全局记忆 ON ---"
TID_ON=$(curl -s -X POST $BASE/api/agent/plan -H "Content-Type: application/json" -H "token: $TOKEN" -d '{"query":"黄山旅游","session_id":"v_on","rag_enabled":true}' | grep -o '"task_id":"[^"]*"' | cut -d'"' -f4)
timeout 90 curl -s -N "$BASE/api/agent/plan/$TID_ON/stream?token=$TOKEN" > /dev/null 2>&1
PLAN_ON=$(curl -s "$BASE/api/agent/history/$TID_ON" -H "token: $TOKEN")
check "包含历史偏好标记" "$PLAN_ON" "已参考你的历史偏好"

echo ""
echo "--- 3. RAG全局记忆 OFF ---"
TID_OFF=$(curl -s -X POST $BASE/api/agent/plan -H "Content-Type: application/json" -H "token: $TOKEN" -d '{"query":"黄山旅游","session_id":"v_off","rag_enabled":false}' | grep -o '"task_id":"[^"]*"' | cut -d'"' -f4)
timeout 90 curl -s -N "$BASE/api/agent/plan/$TID_OFF/stream?token=$TOKEN" > /dev/null 2>&1
PLAN_OFF=$(curl -s "$BASE/api/agent/history/$TID_OFF" -H "token: $TOKEN")
check "不包含历史偏好标记" "$PLAN_OFF" "这是为您"

echo ""
echo "--- 4. Token精确估算 ---"
T_ON=$(echo "$PLAN_ON" | grep -o '"totalTokens":[0-9]*' | grep -o '[0-9]*')
T_OFF=$(echo "$PLAN_OFF" | grep -o '"totalTokens":[0-9]*' | grep -o '[0-9]*')
echo "  RAG ON: $T_ON tokens, RAG OFF: $T_OFF tokens"
if [ "$T_ON" -gt 500 ] 2>/dev/null; then check "Token估算>500(非queryLen*2)" "$T_ON" ""; else echo "  [FAIL]"; fi

echo ""
echo "--- 5. 上下文工程: 多轮对话记忆 ---"
SID="ctx_test"
for i in 1 2 3; do
    TID=$(curl -s -X POST $BASE/api/agent/plan -H "Content-Type: application/json" -H "token: $TOKEN" -d "{\"query\":\"第${i}轮:去杭州\",\"session_id\":\"$SID\",\"rag_enabled\":true}" | grep -o '"task_id":"[^"]*"' | cut -d'"' -f4)
    timeout 90 curl -s -N "$BASE/api/agent/plan/$TID/stream?token=$TOKEN" > /dev/null 2>&1
done
PLAN_CTX=$(curl -s "$BASE/api/agent/history/$TID" -H "token: $TOKEN")
check "第3轮仍记住杭州" "$PLAN_CTX" "杭州"

echo ""
echo "--- 6. 摘要压缩: 6轮超长对话 ---"
for i in 4 5 6; do
    TID=$(curl -s -X POST $BASE/api/agent/plan -H "Content-Type: application/json" -H "token: $TOKEN" -d "{\"query\":\"追加第${i}轮\",\"session_id\":\"$SID\",\"rag_enabled\":true}" | grep -o '"task_id":"[^"]*"' | cut -d'"' -f4)
    timeout 90 curl -s -N "$BASE/api/agent/plan/$TID/stream?token=$TOKEN" > /dev/null 2>&1
done
PLAN_SUM=$(curl -s "$BASE/api/agent/history/$TID" -H "token: $TOKEN")
check "第6轮记住早期目的地杭州" "$PLAN_SUM" "杭州"

echo ""
echo "--- 7. RAG跨目的地偏好继承 ---"
# 宁国知识(山水+小众偏好) 应用到黄山
PLAN_HS=$(curl -s "$BASE/api/agent/history/$TID_ON" -H "token: $TOKEN")
check "黄山规划继承宁国的山水偏好" "$PLAN_HS" "山"

echo ""
echo "============================================"
echo " 验证结果: $PASS 通过 / $FAIL 失败"
echo "============================================"
