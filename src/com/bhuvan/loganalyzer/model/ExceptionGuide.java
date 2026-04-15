package com.bhuvan.loganalyzer.model;

import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class ExceptionGuide {
    private final String exceptionType;
    private final String sourceLabel;
    private final String whatWasWrong;
    private final String howFixed;
    private final List<String> possibleCauses;
    private final List<String> bestPractices;
    private final String servletCode;
    private final String serviceCode;
    private final String daoCode;
    private final String loggerCode;

    public ExceptionGuide(String exceptionType, String whatWasWrong, String howFixed,
            List<String> possibleCauses, List<String> bestPractices,
            String servletCode, String serviceCode, String daoCode, String loggerCode) {
        this(exceptionType, "Built-in guide", whatWasWrong, howFixed, possibleCauses, bestPractices,
                servletCode, serviceCode, daoCode, loggerCode);
    }

    public ExceptionGuide(String exceptionType, String sourceLabel, String whatWasWrong, String howFixed,
            List<String> possibleCauses, List<String> bestPractices,
            String servletCode, String serviceCode, String daoCode, String loggerCode) {
        this.exceptionType = exceptionType;
        this.sourceLabel = sourceLabel;
        this.whatWasWrong = whatWasWrong;
        this.howFixed = howFixed;
        this.possibleCauses = possibleCauses;
        this.bestPractices = bestPractices;
        this.servletCode = servletCode;
        this.serviceCode = serviceCode;
        this.daoCode = daoCode;
        this.loggerCode = loggerCode;
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        json.put("exceptionType", exceptionType);
        json.put("sourceLabel", sourceLabel);
        json.put("whatWasWrong", whatWasWrong);
        json.put("howFixed", howFixed);
        json.put("possibleCauses", new JSONArray(possibleCauses));
        json.put("bestPractices", new JSONArray(bestPractices));
        json.put("servletCode", servletCode);
        json.put("serviceCode", serviceCode);
        json.put("daoCode", daoCode);
        json.put("loggerCode", loggerCode);
        return json;
    }
}
