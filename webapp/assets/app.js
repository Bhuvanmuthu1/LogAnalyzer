const uploadForm = document.getElementById("uploadForm");
const logFileInput = document.getElementById("logFile");
const statusMessage = document.getElementById("statusMessage");
const summarySection = document.getElementById("summarySection");
const levelSection = document.getElementById("levelSection");
const errorsSection = document.getElementById("errorsSection");
const guideSection = document.getElementById("guideSection");
const summaryCards = document.getElementById("summaryCards");
const levelCards = document.getElementById("levelCards");
const groupList = document.getElementById("groupList");
const detailPanel = document.getElementById("detailPanel");
const guidePanel = document.getElementById("guidePanel");
const assistantForm = document.getElementById("assistantForm");
const assistantQuestion = document.getElementById("assistantQuestion");
const assistantMessages = document.getElementById("assistantMessages");
const assistantStatus = document.getElementById("assistantStatus");

let currentGroups = [];
let aiGuidanceEnabled = false;
let currentResult = null;
let selectedGroupIndex = -1;
const assistantHistory = [];

uploadForm.addEventListener("submit", async (event) => {
  event.preventDefault();

  if (!logFileInput.files.length) {
    statusMessage.textContent = "Select a log file first.";
    return;
  }

  const formData = new FormData();
  formData.append("logFile", logFileInput.files[0]);

  statusMessage.textContent = "Analyzing log file...";

  try {
    const response = await fetch("./api/analyze", {
      method: "POST",
      body: formData
    });

    const payload = await response.json();
    if (!response.ok) {
      throw new Error(payload.message || "Analysis failed.");
    }

    statusMessage.textContent = payload.message;
    renderResult(payload.result);
  } catch (error) {
    statusMessage.textContent = error.message;
  }
});

function renderResult(result) {
  currentResult = result;
  selectedGroupIndex = -1;
  summarySection.classList.remove("hidden");
  levelSection.classList.remove("hidden");
  errorsSection.classList.remove("hidden");
  guideSection.classList.remove("hidden");

  summaryCards.innerHTML = "";
  levelCards.innerHTML = "";
  groupList.innerHTML = "";

  const summaries = [
    { label: "Uploaded File", value: result.fileName || "Unknown" },
    { label: "Compressed", value: result.compressed ? "Yes (.gz)" : "No" },
    { label: "Upload Size", value: formatBytes(result.uploadSizeBytes) },
    { label: "Total Lines", value: result.totalLines }
  ];

  summaries.forEach((item) => {
    const card = document.createElement("article");
    card.className = "summary-card";
    card.innerHTML = `<p>${item.label}</p><strong>${item.value}</strong>`;
    summaryCards.appendChild(card);
  });

  Object.entries(result.levelCounts).forEach(([level, count]) => {
    const card = document.createElement("article");
    card.className = "level-card";
    card.innerHTML = `<p>${level}</p><strong>${count}</strong>`;
    levelCards.appendChild(card);
  });

  aiGuidanceEnabled = Boolean(result.aiGuidanceEnabled);
  currentGroups = result.errorGroups || [];

  if (!currentGroups.length) {
    detailPanel.innerHTML = `
      <div class="empty-state">
        <h3>No errors or exceptions found</h3>
        <p>This file did not contain grouped errors, exceptions, or fatal log events.</p>
      </div>
    `;
    return;
  }

  currentGroups.forEach((group, index) => {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "group-item";
    button.innerHTML = `
      <span class="tag">${group.count} occurrences</span>
      <h3>${escapeHtml(group.signature)}</h3>
      <p>${escapeHtml(group.occurrences[0]?.summary || "No summary available")}</p>
    `;
    button.addEventListener("click", () => selectGroup(index));
    groupList.appendChild(button);
  });

  selectGroup(0);
}

function selectGroup(index) {
  selectedGroupIndex = index;
  Array.from(groupList.children).forEach((item, itemIndex) => {
    item.classList.toggle("active", itemIndex === index);
  });

  const group = currentGroups[index];
  if (!group) {
    return;
  }

  const occurrencesMarkup = group.occurrences
    .map((occurrence) => {
      const referencesMarkup = occurrence.sourceReferences.length
        ? occurrence.sourceReferences
            .map((reference) => {
              const lineText = reference.lineNumber ? `Line ${reference.lineNumber}` : "Line not available";
              return `
                <div class="source-row">
                  <strong>${escapeHtml(reference.fileName || "Unknown file")} | ${escapeHtml(lineText)}</strong>
                  <span>${escapeHtml(reference.className || "Unknown class")}</span>
                  <div>${escapeHtml(reference.frameText || "")}</div>
                </div>
              `;
            })
            .join("")
        : `<div class="source-row"><strong>No stack frame extracted</strong><span>The error block did not expose a Java source line.</span></div>`;

      return `
        <article class="occurrence-card">
          <span class="tag">${escapeHtml(occurrence.severity)} | Log line ${occurrence.logLineNumber}</span>
          <h3>${escapeHtml(occurrence.summary)}</h3>
          <div class="source-list">${referencesMarkup}</div>
          <pre class="code-block">${escapeHtml(occurrence.rawBlock)}</pre>
        </article>
      `;
    })
    .join("");

  detailPanel.innerHTML = `
    <div class="section-heading">
      <p class="eyebrow">Selected Group</p>
      <h2>${escapeHtml(group.signature)}</h2>
      <p>${group.count} occurrences found in this upload.</p>
    </div>
    <div class="occurrence-list">${occurrencesMarkup}</div>
  `;

  renderGuide(group.guide);
}

assistantForm.addEventListener("submit", async (event) => {
  event.preventDefault();

  const question = assistantQuestion.value.trim();
  if (!question) {
    assistantStatus.textContent = "Enter a LogScope question first.";
    return;
  }

  appendAssistantMessage("user", question);
  assistantStatus.textContent = "Thinking about your LogScope question...";
  assistantQuestion.value = "";

  try {
    const response = await fetch("./api/assistant", {
      method: "POST",
      headers: {
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        question,
        history: assistantHistory,
        context: buildAssistantContext()
      })
    });

    const payload = await response.json();
    if (!response.ok) {
      throw new Error(payload.message || "Assistant request failed.");
    }

    const answer = payload.answer?.answer || "No answer returned.";
    appendAssistantMessage("assistant", answer);
    assistantStatus.textContent = payload.configured
      ? payload.message
      : "GROQ_API_KEY is missing on the server. Only app-related AI answers work after that is configured.";
  } catch (error) {
    appendAssistantMessage("assistant", error.message);
    assistantStatus.textContent = error.message;
  }
});

function renderGuide(guide) {
  if (!guide) {
    const message = aiGuidanceEnabled
      ? "AI guidance is enabled, but no guide could be generated for this error group. The built-in library also had no match."
      : "Configure the server with GROQ_API_KEY to generate fixes for any error group. Until then, only built-in guides will appear.";
    guidePanel.innerHTML = `
      <div class="empty-state">
        <h3>No guidance available for this error</h3>
        <p>${escapeHtml(message)}</p>
      </div>
    `;
    return;
  }

  guidePanel.innerHTML = `
    <div class="guide-header">
      <span class="tag">${escapeHtml(guide.exceptionType)}</span>
      <span class="tag">${escapeHtml(guide.sourceLabel || "Guide")}</span>
      <h3>What was wrong</h3>
      <p>${escapeHtml(guide.whatWasWrong)}</p>
      <h3>How it should be fixed</h3>
      <p>${escapeHtml(guide.howFixed)}</p>
    </div>
    <div class="guide-grid">
      <article class="guide-card">
        <h3>Possible Causes</h3>
        ${renderList(guide.possibleCauses)}
      </article>
      <article class="guide-card">
        <h3>Best Practices</h3>
        ${renderList(guide.bestPractices)}
      </article>
    </div>
    <article class="guide-card">
      <h3>Servlet Fix</h3>
      <pre class="code-block">${escapeHtml(guide.servletCode)}</pre>
    </article>
    <article class="guide-card">
      <h3>Service Fix</h3>
      <pre class="code-block">${escapeHtml(guide.serviceCode)}</pre>
    </article>
    <article class="guide-card">
      <h3>DAO Fix</h3>
      <pre class="code-block">${escapeHtml(guide.daoCode)}</pre>
    </article>
    <article class="guide-card">
      <h3>Improved Logging</h3>
      <pre class="code-block">${escapeHtml(guide.loggerCode)}</pre>
    </article>
  `;
}

function renderList(items) {
  return `<ul class="guide-list">${items
    .map((item) => `<li>${escapeHtml(item)}</li>`)
    .join("")}</ul>`;
}

function buildAssistantContext() {
  const context = {};

  if (currentResult) {
    context.fileName = currentResult.fileName || null;
    context.totalLines = currentResult.totalLines ?? null;
    context.compressed = Boolean(currentResult.compressed);
    context.aiGuidanceEnabled = Boolean(currentResult.aiGuidanceEnabled);
  }

  const selectedGroup = currentGroups[selectedGroupIndex];
  if (selectedGroup) {
    context.selectedErrorSignature = selectedGroup.signature;
    context.selectedErrorCount = selectedGroup.count;
    context.selectedErrorSummary = selectedGroup.occurrences?.[0]?.summary || null;
    context.selectedErrorSeverity = selectedGroup.occurrences?.[0]?.severity || null;
  }

  return context;
}

function appendAssistantMessage(role, content) {
  const normalizedRole = role === "user" ? "user" : "assistant";
  assistantHistory.push({
    role: normalizedRole,
    content
  });

  if (assistantHistory.length > 8) {
    assistantHistory.splice(0, assistantHistory.length - 8);
  }

  const bubble = document.createElement("article");
  bubble.className = `assistant-bubble assistant-bubble-${normalizedRole}`;
  bubble.textContent = content;
  assistantMessages.appendChild(bubble);
  assistantMessages.scrollTop = assistantMessages.scrollHeight;
}

function formatBytes(bytes) {
  if (!bytes && bytes !== 0) {
    return "-";
  }

  const units = ["B", "KB", "MB", "GB"];
  let size = bytes;
  let unitIndex = 0;

  while (size >= 1024 && unitIndex < units.length - 1) {
    size /= 1024;
    unitIndex += 1;
  }

  return `${size.toFixed(size >= 10 || unitIndex === 0 ? 0 : 1)} ${units[unitIndex]}`;
}

function escapeHtml(value) {
  return String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}
