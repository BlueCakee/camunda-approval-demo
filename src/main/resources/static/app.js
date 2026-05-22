const apiBase = "";
const recentKey = "approval-demo-recent-applications";
let currentApplication = null;

const toast = document.querySelector("#toast");
const applicationFields = document.querySelector("#applicationFields");
const recentList = document.querySelector("#recentList");
const submitForm = document.querySelector("#submitForm");
const lookupForm = document.querySelector("#lookupForm");
const decisionForm = document.querySelector("#decisionForm");
const taskList = document.querySelector("#taskList");
const taskAssigneeInput = document.querySelector("#taskAssigneeInput");

document.querySelectorAll(".nav-item").forEach((button) => {
  button.addEventListener("click", () => {
    document.querySelectorAll(".nav-item").forEach((item) => item.classList.remove("is-active"));
    document.querySelectorAll(".panel").forEach((panel) => panel.classList.remove("is-visible"));
    button.classList.add("is-active");
    document.querySelector(`#${button.dataset.panel}`).classList.add("is-visible");
  });
});

submitForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  const formData = new FormData(submitForm);
  const request = {
    title: formData.get("title"),
    applicant: formData.get("applicant"),
    manager: formData.get("manager"),
    amount: Number(formData.get("amount")),
  };

  const application = await callApi("/api/approvals", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(request),
  });

  setCurrentApplication(application);
  saveRecentApplication(application);
  showToast("申请已提交，流程实例已启动", "success");
});

lookupForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  const applicationId = new FormData(lookupForm).get("applicationId");
  await loadApplication(applicationId);
});

decisionForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  const formData = new FormData(decisionForm);
  const applicationId = formData.get("applicationId");
  const userTaskKey = formData.get("userTaskKey");
  const request = {
    approver: formData.get("approver"),
    decision: formData.get("decision"),
    comment: formData.get("comment"),
  };

  await callApi(`/api/approvals/${applicationId}/tasks/${userTaskKey}/decision`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(request),
  });

  await loadApplication(applicationId);
  showToast("审批动作已提交，等待 Worker 同步最终状态", "success");
});

document.querySelector("#refreshButton").addEventListener("click", async () => {
  if (!currentApplication?.id) {
    showToast("当前没有可刷新的申请", "error");
    return;
  }
  await loadApplication(currentApplication.id);
});

document.querySelector("#clearRecentButton").addEventListener("click", () => {
  localStorage.removeItem(recentKey);
  renderRecentList();
  showToast("最近申请已清空", "success");
});

document.querySelector("#loadTasksButton").addEventListener("click", loadTasks);

async function callApi(path, options = {}) {
  const response = await fetch(`${apiBase}${path}`, options);
  if (!response.ok) {
    const text = await response.text();
    showToast(text || `请求失败: ${response.status}`, "error");
    throw new Error(text || response.statusText);
  }
  return response.json();
}

async function loadApplication(applicationId) {
  const application = await callApi(`/api/approvals/${applicationId}`);
  setCurrentApplication(application);
  saveRecentApplication(application);
  showToast("申请状态已更新", "success");
}

function setCurrentApplication(application) {
  currentApplication = application;
  decisionForm.elements.applicationId.value = application.id || "";
  lookupForm.elements.applicationId.value = application.id || "";
  renderApplication(application);
}

function renderApplication(application) {
  const statusClass = {
    APPROVED: "approved",
    REJECTED: "rejected",
  }[application.status] || "";

  const rows = [
    ["申请 ID", application.id],
    ["业务编号", application.businessKey],
    ["状态", `<span class="status-pill ${statusClass}">${application.status}</span>`],
    ["流程实例", application.processInstanceKey],
    ["申请人", application.applicant],
    ["主管", application.manager],
    ["金额", formatMoney(application.amount)],
    ["最后意见", application.lastComment || "-"],
  ];

  applicationFields.innerHTML = rows
    .map(([label, value]) => `<div><dt>${label}</dt><dd>${renderFieldValue(value)}</dd></div>`)
    .join("");
}

function saveRecentApplication(application) {
  const recentApplications = readRecentApplications()
    .filter((item) => item.id !== application.id)
    .slice(0, 5);
  recentApplications.unshift({
    id: application.id,
    title: application.title,
    status: application.status,
    businessKey: application.businessKey,
  });
  localStorage.setItem(recentKey, JSON.stringify(recentApplications));
  renderRecentList();
}

function readRecentApplications() {
  try {
    return JSON.parse(localStorage.getItem(recentKey) || "[]");
  } catch (error) {
    return [];
  }
}

function renderRecentList() {
  const recentApplications = readRecentApplications();
  if (recentApplications.length === 0) {
    recentList.innerHTML = '<p class="empty-text">暂无最近申请</p>';
    return;
  }

  recentList.innerHTML = recentApplications
    .map(
      (application) => `
        <button class="recent-item" type="button" data-id="${application.id}">
          <strong>${escapeHtml(application.title || application.businessKey)}</strong>
          <span>${escapeHtml(application.status)} · ${escapeHtml(application.id)}</span>
        </button>
      `
    )
    .join("");

  recentList.querySelectorAll(".recent-item").forEach((button) => {
    button.addEventListener("click", () => loadApplication(button.dataset.id));
  });
}

async function loadTasks() {
  const assignee = taskAssigneeInput.value.trim();
  if (!assignee) {
    showToast("请先填写审批人", "error");
    return;
  }

  const tasks = await callApi(`/api/approval-tasks?assignee=${encodeURIComponent(assignee)}`);
  renderTasks(tasks);
  showToast(`已加载 ${tasks.length} 个待办任务`, "success");
}

function renderTasks(tasks) {
  if (tasks.length === 0) {
    taskList.innerHTML = '<p class="empty-text">当前审批人暂无待办</p>';
    return;
  }

  taskList.innerHTML = tasks
    .map(
      (task) => `
        <div class="task-item">
          <div>
            <strong>${escapeHtml(task.name || task.elementId)}</strong>
            <span>userTaskKey: ${escapeHtml(task.userTaskKey)} · 流程实例: ${escapeHtml(task.processInstanceKey)}</span>
          </div>
          <button type="button" data-task-key="${escapeHtml(task.userTaskKey)}" data-assignee="${escapeHtml(task.assignee)}">使用</button>
        </div>
      `
    )
    .join("");

  taskList.querySelectorAll("button").forEach((button) => {
    button.addEventListener("click", () => {
      decisionForm.elements.userTaskKey.value = button.dataset.taskKey;
      decisionForm.elements.approver.value = button.dataset.assignee || taskAssigneeInput.value;
      showToast("已填入用户任务 key", "success");
    });
  });
}

async function checkEngine() {
  const engineState = document.querySelector("#engineState");
  const engineDetail = document.querySelector("#engineDetail");
  try {
    const response = await fetch("http://localhost:9090/v2/topology");
    const topology = await response.json();
    const broker = topology.brokers?.[0];
    engineState.textContent = broker ? "运行中" : "已连接";
    engineDetail.textContent = broker
      ? `Broker ${broker.nodeId} · ${broker.partitions?.[0]?.health || "unknown"}`
      : "Camunda REST 可访问";
  } catch (error) {
    engineState.textContent = "未连接";
    engineDetail.textContent = "检查 localhost:9090";
  }
}

function showToast(message, type = "info") {
  toast.classList.toggle("is-error", type === "error");
  toast.classList.toggle("is-success", type === "success");
  toast.innerHTML = `<span>${message}</span>`;
}

function formatMoney(amount) {
  if (amount === null || amount === undefined) {
    return "-";
  }
  return new Intl.NumberFormat("zh-CN", {
    style: "currency",
    currency: "CNY",
  }).format(amount);
}

function renderFieldValue(value) {
  if (typeof value === "string" && value.startsWith("<span class=\"status-pill")) {
    return value;
  }
  return escapeHtml(value ?? "-");
}

function escapeHtml(value) {
  return String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#039;");
}

renderRecentList();
checkEngine();
