package com.bhuvan.loganalyzer.servlet;

import com.bhuvan.loganalyzer.model.AnalysisResult;
import com.bhuvan.loganalyzer.service.LogAnalysisService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.zip.GZIPInputStream;
import org.json.JSONObject;

@WebServlet("/api/analyze")
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 25 * 1024 * 1024,
        maxRequestSize = 30 * 1024 * 1024)
public class AnalyzeLogServlet extends HttpServlet {
    private static final long MAX_UNCOMPRESSED_GZIP_BYTES = 200L * 1024 * 1024;
    private final LogAnalysisService analysisService = new LogAnalysisService();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        Part logPart = request.getPart("logFile");
        if (logPart == null || logPart.getSize() == 0) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(new JSONObject().put("message", "Upload a .log, .txt, or .gz file.").toString());
            return;
        }

        String submittedFileName = logPart.getSubmittedFileName();
        if (!isAllowedFileType(submittedFileName)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(new JSONObject()
                    .put("message", "Only .log, .txt, and .gz files are allowed.")
                    .toString());
            return;
        }

        byte[] fileBytes;
        try (InputStream inputStream = logPart.getInputStream()) {
            fileBytes = inputStream.readAllBytes();
        }

        if (isGzipFile(submittedFileName)) {
            validateUncompressedGzipSize(fileBytes, response);
            if (response.isCommitted()) {
                return;
            }
        }

        AnalysisResult result = analysisService.analyze(fileBytes, submittedFileName);

        JSONObject json = new JSONObject();
        json.put("message", "Log file analyzed successfully.");
        json.put("result", result.toJson());
        response.getWriter().write(json.toString());
    }

    private boolean isAllowedFileType(String submittedFileName) {
        if (submittedFileName == null || submittedFileName.isBlank()) {
            return false;
        }

        String normalized = submittedFileName.toLowerCase(Locale.ROOT);
        return normalized.endsWith(".log") || normalized.endsWith(".txt") || normalized.endsWith(".gz");
    }

    private boolean isGzipFile(String submittedFileName) {
        return submittedFileName != null && submittedFileName.toLowerCase(Locale.ROOT).endsWith(".gz");
    }

    private void validateUncompressedGzipSize(byte[] fileBytes, HttpServletResponse response) throws IOException {
        long totalBytes = 0L;
        byte[] buffer = new byte[8192];

        try (GZIPInputStream gzipInputStream = new GZIPInputStream(new ByteArrayInputStream(fileBytes))) {
            int bytesRead;
            while ((bytesRead = gzipInputStream.read(buffer)) != -1) {
                totalBytes += bytesRead;
                if (totalBytes > MAX_UNCOMPRESSED_GZIP_BYTES) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.getWriter().write(new JSONObject()
                            .put("message", "The uploaded .gz file exceeds the 200MB uncompressed size limit.")
                            .toString());
                    return;
                }
            }
        }
    }
}
