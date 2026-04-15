package com.bhuvan.loganalyzer.model;

import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class AnalysisResult {
    private final String fileName;
    private final boolean compressed;
    private final long uploadSizeBytes;
    private final long totalLines;
    private final boolean aiGuidanceEnabled;
    private final Map<String, Integer> levelCounts;
    private final List<ErrorGroup> errorGroups;

    public AnalysisResult(String fileName, boolean compressed, long uploadSizeBytes, long totalLines,
            boolean aiGuidanceEnabled, Map<String, Integer> levelCounts, List<ErrorGroup> errorGroups) {
        this.fileName = fileName;
        this.compressed = compressed;
        this.uploadSizeBytes = uploadSizeBytes;
        this.totalLines = totalLines;
        this.aiGuidanceEnabled = aiGuidanceEnabled;
        this.levelCounts = levelCounts;
        this.errorGroups = errorGroups;
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        json.put("fileName", fileName);
        json.put("compressed", compressed);
        json.put("uploadSizeBytes", uploadSizeBytes);
        json.put("totalLines", totalLines);
        json.put("aiGuidanceEnabled", aiGuidanceEnabled);
        json.put("levelCounts", new JSONObject(levelCounts));

        JSONArray groupsJson = new JSONArray();
        for (ErrorGroup group : errorGroups) {
            groupsJson.put(group.toJson());
        }
        json.put("errorGroups", groupsJson);
        return json;
    }
}
