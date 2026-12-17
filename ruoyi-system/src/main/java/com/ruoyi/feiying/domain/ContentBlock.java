package com.ruoyi.feiying.domain;

/** Ordered native article content. Text is always plain text, never executable HTML. */
public class ContentBlock {
    private String type;
    private String text;
    private String src;
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public String getSrc() { return src; }
    public void setSrc(String src) { this.src = src; }
}
