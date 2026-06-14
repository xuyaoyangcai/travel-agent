package com.example.travel_agent.service.react;

import java.util.Map;

/**
 * ReAct 单步推理结果
 * 封装 Thought → Action → Observation 循环中的一步
 */
public class ReActStep {

    public enum StepType {
        THOUGHT,
        ACTION,
        OBSERVATION,
        FINAL_ANSWER
    }

    private final StepType stepType;
    private final String thought;
    private final String actionName;
    private final Map<String, Object> actionInput;
    private final Object observation;
    private final String finalAnswer;
    private final int stepNumber;

    private ReActStep(Builder builder) {
        this.stepType = builder.stepType;
        this.thought = builder.thought;
        this.actionName = builder.actionName;
        this.actionInput = builder.actionInput;
        this.observation = builder.observation;
        this.finalAnswer = builder.finalAnswer;
        this.stepNumber = builder.stepNumber;
    }

    public static Builder builder() {
        return new Builder();
    }

    public StepType getStepType() {
        return stepType;
    }

    public String getThought() {
        return thought;
    }

    public String getActionName() {
        return actionName;
    }

    public Map<String, Object> getActionInput() {
        return actionInput;
    }

    public Object getObservation() {
        return observation;
    }

    public String getFinalAnswer() {
        return finalAnswer;
    }

    public int getStepNumber() {
        return stepNumber;
    }

    public boolean isFinal() {
        return stepType == StepType.FINAL_ANSWER;
    }

    public boolean hasAction() {
        return stepType == StepType.ACTION && actionName != null;
    }

    @Override
    public String toString() {
        switch (stepType) {
            case THOUGHT:
                return String.format("Step %d: Thought: %s", stepNumber, thought);
            case ACTION:
                return String.format("Step %d: Action: %s(%s)", stepNumber, actionName, actionInput);
            case OBSERVATION:
                return String.format("Step %d: Observation: %s", stepNumber, observation);
            case FINAL_ANSWER:
                return String.format("Step %d: Final Answer: %s...", stepNumber,
                        finalAnswer != null && finalAnswer.length() > 50
                                ? finalAnswer.substring(0, 50) + "..."
                                : finalAnswer);
            default:
                return String.format("Step %d: %s", stepNumber, stepType);
        }
    }

    public static class Builder {
        private StepType stepType;
        private String thought;
        private String actionName;
        private Map<String, Object> actionInput;
        private Object observation;
        private String finalAnswer;
        private int stepNumber;

        public Builder stepType(StepType stepType) {
            this.stepType = stepType;
            return this;
        }

        public Builder thought(String thought) {
            this.thought = thought;
            return this;
        }

        public Builder actionName(String actionName) {
            this.actionName = actionName;
            return this;
        }

        public Builder actionInput(Map<String, Object> actionInput) {
            this.actionInput = actionInput;
            return this;
        }

        public Builder observation(Object observation) {
            this.observation = observation;
            return this;
        }

        public Builder finalAnswer(String finalAnswer) {
            this.finalAnswer = finalAnswer;
            return this;
        }

        public Builder stepNumber(int stepNumber) {
            this.stepNumber = stepNumber;
            return this;
        }

        public ReActStep build() {
            return new ReActStep(this);
        }
    }
}
