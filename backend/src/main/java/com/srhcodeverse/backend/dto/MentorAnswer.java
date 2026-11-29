package com.srhcodeverse.backend.dto;

import java.util.List;

/** Unified mentor response with an honest source label. */
public class MentorAnswer {

    private final String answer;
    private final String source;
    private final String label;
    private final String category;
    private final String model;
    private final List<String> suggestions;
    private final String notice;

    public MentorAnswer(String answer, String source, String label, String category,
                        String model, List<String> suggestions, String notice) {
        this.answer = answer;
        this.source = source;
        this.label = label;
        this.category = category;
        this.model = model;
        this.suggestions = suggestions == null ? List.of() : suggestions;
        this.notice = notice == null ? "" : notice;
    }

    public String getAnswer() { return answer; }
    public String getSource() { return source; }
    public String getLabel() { return label; }
    public String getCategory() { return category; }
    public String getModel() { return model; }
    public List<String> getSuggestions() { return suggestions; }
    public String getNotice() { return notice; }
}
