package com.bhuvan.loganalyzer.model;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class ErrorGroup {
    private final String signature;
    private final ExceptionGuide guide;
    private final List<ErrorOccurrence> occurrences = new ArrayList<>();

    public ErrorGroup(String signature, ExceptionGuide guide) {
        this.signature = signature;
        this.guide = guide;
    }

    public void addOccurrence(ErrorOccurrence occurrence) {
        occurrences.add(occurrence);
    }

    public int getCount() {
        return occurrences.size();
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        json.put("signature", signature);
        json.put("count", getCount());
        json.put("guide", guide == null ? JSONObject.NULL : guide.toJson());

        JSONArray occurrencesJson = new JSONArray();
        for (ErrorOccurrence occurrence : occurrences) {
            occurrencesJson.put(occurrence.toJson());
        }
        json.put("occurrences", occurrencesJson);
        return json;
    }
}
