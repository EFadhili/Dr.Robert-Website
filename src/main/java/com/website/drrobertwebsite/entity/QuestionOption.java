package com.website.drrobertwebsite.entity;

import jakarta.persistence.*;

/**
 * One selectable answer choice belonging to a {@link Question}. This is the piece that was
 * missing from the schema entirely -- Question.optionCount told the frontend how many boxes
 * to render, but there was no table anywhere holding what actually goes INSIDE each box.
 * That's why every option rendered empty: the content was never persisted, not a rendering bug.
 */
@Entity
@Table(name = "question_options")
public class QuestionOption {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    /** "A".."F" -- matches the seed JSON's options[].id exactly. */
    @Column(name = "option_letter", nullable = false, length = 1)
    private String optionLetter;

    /** 0-5, so options can be reliably ordered regardless of DB row insertion order. */
    @Column(name = "option_order", nullable = false)
    private int optionOrder;

    /** "image" or "text" -- mirrors the parent Question's optionType. */
    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "svg_content", columnDefinition = "text")
    private String svgContent;

    @Column(name = "text_content", length = 500)
    private String textContent;

    protected QuestionOption() {
        // JPA
    }

    public QuestionOption(String optionLetter, int optionOrder, String contentType,
                           String svgContent, String textContent) {
        this.optionLetter = optionLetter;
        this.optionOrder = optionOrder;
        this.contentType = contentType;
        this.svgContent = svgContent;
        this.textContent = textContent;
    }

    public String getId() { return id; }
    public Question getQuestion() { return question; }
    public void setQuestion(Question question) { this.question = question; }
    public String getOptionLetter() { return optionLetter; }
    public int getOptionOrder() { return optionOrder; }
    public String getContentType() { return contentType; }
    public String getSvgContent() { return svgContent; }
    public String getTextContent() { return textContent; }
}
