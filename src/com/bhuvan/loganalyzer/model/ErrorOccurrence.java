package com.bhuvan.loganalyzer.model;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class ErrorOccurrence {
    private final long logLineNumber;
    private final String severity;
    private final String summary;
    private final String rawBlock;
    private final List<SourceReference> sourceReferences;

    public ErrorOccurrence(long logLineNumber, String severity, String summary, String rawBlock,
            List<SourceReference> sourceReferences) {
        this.logLineNumber = logLineNumber;
        this.severity = severity;
        this.summary = summary;
        this.rawBlock = rawBlock;
        this.sourceReferences = new ArrayList<>(sourceReferences);
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        json.put("logLineNumber", logLineNumber);
        json.put("severity", severity);
        json.put("summary", summary);
        json.put("rawBlock", rawBlock);

        JSONArray referencesJson = new JSONArray();
        for (SourceReference reference : sourceReferences) {
            referencesJson.put(reference.toJson());
        }
        json.put("sourceReferences", referencesJson);
        return json;
    }
}

