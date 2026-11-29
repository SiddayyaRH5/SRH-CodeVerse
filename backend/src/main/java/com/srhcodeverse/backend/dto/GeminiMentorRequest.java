package com.srhcodeverse.backend.dto;

import java.util.ArrayList;
import java.util.List;

/** Request contract for the authenticated AI mentor chat endpoint. */
public class GeminiMentorRequest {

    private String message;
    private String mentorAction;
    private boolean consentAccepted;
    private boolean shareContext;
    private List<Turn> history = new ArrayList<>();
    private MentorContext context = new MentorContext();

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getMentorAction() { return mentorAction; }
    public void setMentorAction(String mentorAction) { this.mentorAction = mentorAction; }

    public boolean isConsentAccepted() { return consentAccepted; }
    public void setConsentAccepted(boolean consentAccepted) { this.consentAccepted = consentAccepted; }

    public boolean isShareContext() { return shareContext; }
    public void setShareContext(boolean shareContext) { this.shareContext = shareContext; }

    public List<Turn> getHistory() { return history; }
    public void setHistory(List<Turn> history) { this.history = history == null ? new ArrayList<>() : history; }

    public MentorContext getContext() { return context; }
    public void setContext(MentorContext context) { this.context = context == null ? new MentorContext() : context; }

    /** Bounded prior turn: role is "user" or "mentor". */
    public static class Turn {
        private String role;
        private String content;

        public Turn() {}

        public Turn(String role, String content) {
            this.role = role;
            this.content = content;
        }

        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
    }

    /** Optional coding context, only used when the user explicitly shares it. */
    public static class MentorContext {
        private String problemTitle;
        private String problemStatement;
        private String programmingLanguage;
        private String sourceCode;
        private String executionResult;
        private String compilerError;
        private String selectedContext;

        public String getProblemTitle() { return problemTitle; }
        public void setProblemTitle(String value) { this.problemTitle = value; }

        public String getProblemStatement() { return problemStatement; }
        public void setProblemStatement(String value) { this.problemStatement = value; }

        public String getProgrammingLanguage() { return programmingLanguage; }
        public void setProgrammingLanguage(String value) { this.programmingLanguage = value; }

        public String getSourceCode() { return sourceCode; }
        public void setSourceCode(String value) { this.sourceCode = value; }

        public String getExecutionResult() { return executionResult; }
        public void setExecutionResult(String value) { this.executionResult = value; }

        public String getCompilerError() { return compilerError; }
        public void setCompilerError(String value) { this.compilerError = value; }

        public String getSelectedContext() { return selectedContext; }
        public void setSelectedContext(String value) { this.selectedContext = value; }
    }
}
