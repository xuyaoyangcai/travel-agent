package com.example.travel_agent.service.tool;

/**
 * 工具执行结果封装
 * 统一成功/失败返回格式，便于LLM理解处理
 */
public class ToolResult {

    private final boolean success;
    private final String content;
    private final String errorMessage;

    private ToolResult(boolean success, String content, String errorMessage) {
        this.success = success;
        this.content = content;
        this.errorMessage = errorMessage;
    }

    /**
     * 成功返回
     * @param content 工具执行结果内容（JSON格式字符串）
     */
    public static ToolResult success(String content) {
        return new ToolResult(true, content, null);
    }

    /**
     * 失败返回
     * @param errorMessage 错误信息
     */
    public static ToolResult error(String errorMessage) {
        return new ToolResult(false, null, errorMessage);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getContent() {
        return content;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    /**
     * 获取用于返回给LLM的格式化输出
     */
    public String toOutput() {
        if (success) {
            return content;
        } else {
            return "{\"error\": true, \"message\": \"" + errorMessage.replace("\"", "'") + "\"}";
        }
    }
}
