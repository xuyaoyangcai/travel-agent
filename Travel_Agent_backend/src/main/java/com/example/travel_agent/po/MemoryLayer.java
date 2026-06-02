package com.example.travel_agent.po;

public class MemoryLayer {
    private MemoryType type;
    private String content;
    private int estimatedTokens;
    private double priorityWeight;

    public MemoryLayer() {}

    public MemoryLayer(MemoryType type, String content, int estimatedTokens, double priorityWeight) {
        this.type = type;
        this.content = content;
        this.estimatedTokens = estimatedTokens;
        this.priorityWeight = priorityWeight;
    }

    public MemoryType getType() { return type; }
    public void setType(MemoryType type) { this.type = type; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public int getEstimatedTokens() { return estimatedTokens; }
    public void setEstimatedTokens(int estimatedTokens) { this.estimatedTokens = estimatedTokens; }
    public double getPriorityWeight() { return priorityWeight; }
    public void setPriorityWeight(double priorityWeight) { this.priorityWeight = priorityWeight; }
}
