package com.bhuvan.loganalyzer.servlet;

import com.bhuvan.loganalyzer.service.GroqAssistantService;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.annotation.WebServlet;
import java.io.IOException;
import org.json.JSONArray;
import org.json.JSONObject;

@WebServlet("/api/assistant")
public class AssistantServlet extends HttpServlet {
    private final GroqAssistantService assistantService = new GroqAssistantService();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject payload;
        try {
            String body = request.getReader().lines().reduce("", String::concat);
            payload = body == null || body.isBlank() ? new JSONObject() : new JSONObject(body);
        } catch (RuntimeException ex) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(new JSONObject()
                    .put("message", "Request body must be valid JSON.")
                    .toString());
            return;
        }

        String question = payload.optString("question", "").trim();
        if (question.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(new JSONObject()
                    .put("message", "Question is required.")
                    .toString());
            return;
        }

        JSONArray history = payload.optJSONArray("history");
        JSONObject context = payload.optJSONObject("context");
        JSONObject answer = assistantService.answerQuestion(question, history, context);

        response.getWriter().write(new JSONObject()
                .put("message", "Assistant response generated.")
                .put("configured", assistantService.isConfigured())
                .put("answer", answer)
                .toString());
    }
}
