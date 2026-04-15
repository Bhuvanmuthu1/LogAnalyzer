                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                        package com.bhuvan.loganalyzer.service;

import com.bhuvan.loganalyzer.model.AnalysisResult;
import com.bhuvan.loganalyzer.model.ErrorGroup;
import com.bhuvan.loganalyzer.model.ErrorOccurrence;
import com.bhuvan.loganalyzer.model.ExceptionGuide;
import com.bhuvan.loganalyzer.model.SourceReference;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

public class LogAnalysisService {
    private static final Pattern EXCEPTION_PATTERN = Pattern.compile(
            "([a-zA-Z_$][\\w$]*(?:\\.[a-zA-Z_$][\\w$]*)*(?:Exception|Error))(?:\\s*:\\s*(.*))?");
    private static final Pattern STACK_TRACE_PATTERN = Pattern.compile(
            "\\bat\\s+([\\w.$<>]+)\\(([^:()]+)(?::(\\d+))?\\)");
    private static final Pattern LOG_LEVEL_PATTERN = Pattern.compile("\\b(TRACE|DEBUG|INFO|WARN|ERROR|FATAL|SEVERE)\\b");
    private static final Pattern LOG_PREFIX_PATTERN = Pattern.compile(
            "^(\\d{4}-\\d{2}-\\d{2}|\\d{2}:\\d{2}:\\d{2}|[A-Z][a-z]{2}\\s+\\d{1,2},\\s+\\d{4})");
    private final GroqGuideService groqGuideService = new GroqGuideService();

    public AnalysisResult analyze(byte[] fileBytes, String fileName) throws IOException {
        boolean compressed = isGzip(fileBytes, fileName);
        InputStream inputStream = compressed
                ? new GZIPInputStream(new ByteArrayInputStream(fileBytes))
                : new ByteArrayInputStream(fileBytes);

        Map<String, Integer> levelCounts = new LinkedHashMap<>();
        levelCounts.put("ERROR", 0);
        levelCounts.put("WARN", 0);
        levelCounts.put("INFO", 0);
        levelCounts.put("DEBUG", 0);
        levelCounts.put("TRACE", 0);
        levelCounts.put("FATAL", 0);

        Map<String, ErrorGroup> groupedErrors = new LinkedHashMap<>();
        long totalLines = 0L;

        List<String> activeBlock = new ArrayList<>();
        long activeStartLine = -1L;
        String activeSeverity = "ERROR";

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                totalLines++;

                incrementLevelCounts(line, levelCounts);

                if (!activeBlock.isEmpty()) {
                    if (isContinuationLine(line)) {
                        activeBlock.add(line);
                        continue;
                    }

                    storeErrorGroup(groupedErrors, activeBlock, activeStartLine, activeSeverity);
                    activeBlock = new ArrayList<>();
                    activeStartLine = -1L;
                    activeSeverity = "ERROR";
                }

                if (isErrorStarter(line)) {
                    activeBlock.add(line);
                    activeStartLine = totalLines;
                    activeSeverity = detectSeverity(line);
                    if ("UNKNOWN".equals(activeSeverity)) {
                        activeSeverity = "ERROR";
                    }
                }
            }
        }

        if (!activeBlock.isEmpty()) {
            storeErrorGroup(groupedErrors, activeBlock, activeStartLine, activeSeverity);
        }

        List<ErrorGroup> errorGroups = new ArrayList<>(groupedErrors.values());
        errorGroups.sort(Comparator.comparingInt(ErrorGroup::getCount).reversed());

        return new AnalysisResult(
                fileName,
                compressed,
                fileBytes.length,
                totalLines,
                groqGuideService.isConfigured(),
                levelCounts,
                errorGroups);
    }

    private void incrementLevelCounts(String line, Map<String, Integer> levelCounts) {
        Matcher matcher = LOG_LEVEL_PATTERN.matcher(line);
        if (matcher.find()) {
            String level = normalizeSeverity(matcher.group(1));
            levelCounts.put(level, levelCounts.getOrDefault(level, 0) + 1);
        }
    }

    private boolean isGzip(byte[] fileBytes, String fileName) {
        return (fileName != null && fileName.toLowerCase(Locale.ROOT).endsWith(".gz"))
                || (fileBytes.length >= 2 && (fileBytes[0] & 0xff) == 0x1f && (fileBytes[1] & 0xff) == 0x8b);
    }

    private boolean isErrorStarter(String line) {
        if (line == null || line.isBlank()) {
            return false;
        }

        if (EXCEPTION_PATTERN.matcher(line).find()) {
            return true;
        }

        String severity = detectSeverity(line);
        return Arrays.asList("ERROR", "FATAL").contains(severity);
    }

    private boolean isContinuationLine(String line) {
        if (line == null || line.isBlank()) {
            return false;
        }

        String trimmedLine = line.trim();
        if (trimmedLine.startsWith("at ")
                || trimmedLine.startsWith("Caused by:")
                || trimmedLine.startsWith("Suppressed:")
                || trimmedLine.matches("\\.\\.\\. \\d+ more")) {
            return true;
        }

        return !LOG_PREFIX_PATTERN.matcher(line).find() && (line.startsWith("\t") || line.startsWith(" "));
    }

    private void storeErrorGroup(Map<String, ErrorGroup> groupedErrors, List<String> lines, long startLineNumber,
            String severity) {
        String rawBlock = String.join("\n", lines);
        String signature = extractSignature(lines.get(0));
        String summary = buildSummary(lines.get(0), signature);
        List<SourceReference> references = extractSourceReferences(lines);
        ErrorOccurrence occurrence = new ErrorOccurrence(startLineNumber, severity, summary, rawBlock, references);
        ErrorGroup group = groupedErrors.get(signature);
        if (group == null) {
            ExceptionGuide guide = groqGuideService.generateGuide(signature, summary, rawBlock, references);
            if (guide == null) {
                guide = ExceptionGuideLibrary.findGuide(signature, summary);
            }
            group = new ErrorGroup(signature, guide);
            groupedErrors.put(signature, group);
        }
        group.addOccurrence(occurrence);
    }

    private String extractSignature(String firstLine) {
        Matcher matcher = EXCEPTION_PATTERN.matcher(firstLine);
        if (matcher.find()) {
            String fullName = matcher.group(1);
            int lastDotIndex = fullName.lastIndexOf('.');
            return lastDotIndex >= 0 ? fullName.substring(lastDotIndex + 1) : fullName;
        }

        String sanitized = firstLine.replaceAll("^.*\\b(ERROR|FATAL)\\b\\s*[:\\-]?\\s*", "");
        sanitized = sanitized.trim();
        return sanitized.isEmpty() ? "UnknownError" : sanitized;
    }

    private String buildSummary(String firstLine, String signature) {
        Matcher matcher = EXCEPTION_PATTERN.matcher(firstLine);
        if (matcher.find() && matcher.group(2) != null && !matcher.group(2).isBlank()) {
            return signature + ": " + matcher.group(2).trim();
        }

        return firstLine.trim();
    }

    private String detectSeverity(String line) {
        Matcher matcher = LOG_LEVEL_PATTERN.matcher(line);
        return matcher.find() ? normalizeSeverity(matcher.group(1)) : "UNKNOWN";
    }

    private String normalizeSeverity(String severity) {
        String normalized = severity.toUpperCase(Locale.ROOT);
        return "SEVERE".equals(normalized) ? "ERROR" : normalized;
    }

    private List<SourceReference> extractSourceReferences(List<String> lines) {
        List<SourceReference> references = new ArrayList<>();

        for (String line : lines) {
            Matcher matcher = STACK_TRACE_PATTERN.matcher(line);
            if (matcher.find()) {
                String methodPath = matcher.group(1);
                String fileName = matcher.group(2);
                String lineNumberText = matcher.group(3);
                Integer lineNumber = lineNumberText == null ? null : Integer.valueOf(lineNumberText);
                int lastDotIndex = methodPath.lastIndexOf('.');
                String className = lastDotIndex > 0 ? methodPath.substring(0, lastDotIndex) : methodPath;
                references.add(new SourceReference(className, fileName, lineNumber, line.trim()));
            }
        }

        return references;
    }
}
