package com.bhuvan.loganalyzer.model;

import org.json.JSONObject;

public class SourceReference {
    private final String className;
    private final String fileName;
    private final Integer lineNumber;
    private final String frameText;

    public SourceReference(String className, String fileName, Integer lineNumber, String frameText) {
        this.className = className;
        this.fileName = fileName;
        this.lineNumber = lineNumber;
        this.frameText = frameText;
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        json.put("className", className);
        json.put("fileName", fileName);
        json.put("lineNumber", lineNumber == null ? JSONObject.NULL : lineNumber);
        json.put("frameText", frameText);
        return json;
    }
}

