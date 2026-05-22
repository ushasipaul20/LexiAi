// LexFlow AI Practice Management Logic
document.addEventListener('DOMContentLoaded', () => {
    // Application State
    let activePage = 'page-dashboard';
    let cases = [];
    let activeCaseId = null;
    let activeCase = null;
    let activeEvidenceAnalysis = null; // Stored analysis result for modal view

    // Page Elements
    const pages = document.querySelectorAll('.page-pane');
    const navItems = document.querySelectorAll('.nav-item');
    const viewTitle = document.getElementById('view-title');
    const viewSubtitle = document.getElementById('view-subtitle');
    const globalHeaderActions = document.getElementById('global-header-actions');
    const toastContainer = document.getElementById('toast-container');
    const reminderCountBadge = document.getElementById('reminder-count');

    // Modals
    const createCaseModal = document.getElementById('create-case-modal');
    const scheduleHearingModal = document.getElementById('schedule-hearing-modal');
    const addTaskModal = document.getElementById('add-task-modal');
    const evidenceAnalysisModal = document.getElementById('evidence-analysis-modal');
    const loadingOverlay = document.getElementById('loading-overlay');

    localStorage.removeItem('gemini_api_key');

    // --- NAVIGATION ROUTING ---
    navItems.forEach(item => {
        item.addEventListener('click', () => {
            const pageId = item.getAttribute('data-page');
            navigateToPage(pageId);
        });
    });

    function navigateToPage(pageId) {
        // Toggle Sidebar Active
        navItems.forEach(item => {
            item.classList.toggle('active', item.getAttribute('data-page') === pageId);
        });

        // Toggle Viewable Pane
        pages.forEach(page => {
            page.classList.toggle('active-pane', page.id === pageId);
        });

        activePage = pageId;

        // Header Updates & Reload Actions
        globalHeaderActions.style.display = 'block';

        if (pageId === 'page-dashboard') {
            viewTitle.textContent = 'Practice Dashboard';
            viewSubtitle.textContent = 'Welcome back, Counselor. Here is your practice summary.';
            loadDashboardStats();
        } else if (pageId === 'page-cases') {
            viewTitle.textContent = 'Cases Directory';
            viewSubtitle.textContent = 'Access and manage client legal files.';
            loadCasesList();
        } else if (pageId === 'page-hearings') {
            viewTitle.textContent = 'Hearings Planner';
            viewSubtitle.textContent = 'Master schedule of all hearings, trials, and depositions.';
            loadGlobalHearingsTimeline();
        } else if (pageId === 'page-reminders') {
            viewTitle.textContent = 'Reminders & Deadlines';
            viewSubtitle.textContent = 'Checklist deadlines and hearings due in the next 3 days.';
            loadGlobalReminders();
        }
    }

    // Initialize View
    navigateToPage('page-dashboard');

    // --- TOAST NOTIFICATIONS ---
    function showToast(message, type = 'info') {
        const toast = document.createElement('div');
        toast.className = `toast toast-${type}`;
        
        let icon = '<i class="fa-solid fa-info-circle"></i>';
        if (type === 'success') icon = '<i class="fa-solid fa-circle-check"></i>';
        if (type === 'error') icon = '<i class="fa-solid fa-circle-exclamation"></i>';

        toast.innerHTML = `${icon} <span>${escapeHtml(message)}</span>`;
        toastContainer.appendChild(toast);

        setTimeout(() => {
            toast.style.animation = 'slideIn 0.3s reverse forwards';
            setTimeout(() => toast.remove(), 300);
        }, 4000);
    }

    // Close Modals Trigger
    document.querySelectorAll('[data-close-modal]').forEach(btn => {
        btn.addEventListener('click', () => {
            const modalId = btn.getAttribute('data-close-modal');
            document.getElementById(modalId).classList.remove('active');
        });
    });

    // Modal click-out listener
    [createCaseModal, scheduleHearingModal, addTaskModal, evidenceAnalysisModal].forEach(modal => {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) modal.classList.remove('active');
        });
    });

    // --- DASHBOARD STATS & TIMELINE LOADING ---
    async function loadDashboardStats() {
        try {
            const res = await fetch('/api/stats');
            if (!res.ok) throw new Error('Failed to retrieve statistics.');
            const data = await res.json();

            // Populate dashboard count widgets
            document.getElementById('stat-active-cases').textContent = data.activeCases || 0;
            document.getElementById('stat-upcoming-hearings').textContent = data.upcomingHearingsCount || 0;
            document.getElementById('stat-pending-tasks').textContent = data.pendingTasksCount || 0;
            document.getElementById('stat-due-reminders').textContent = data.reminders ? data.reminders.length : 0;
            
            // Set Sidebar reminder badge count
            reminderCountBadge.textContent = data.reminders ? data.reminders.length : 0;
            reminderCountBadge.style.display = data.reminders && data.reminders.length > 0 ? 'inline-block' : 'none';

            // Render Hearings Timeline
            const hearingsTimeline = document.getElementById('dash-hearings-timeline');
            if (data.upcomingHearings && data.upcomingHearings.length > 0) {
                hearingsTimeline.innerHTML = data.upcomingHearings.map(h => `
                    <div class="timeline-item active">
                        <div class="timeline-badge"></div>
                        <div class="timeline-content">
                            <div class="timeline-time">${formatDateTime(h.date)}</div>
                            <div class="timeline-title">${escapeHtml(h.type || 'Court Appearance')}</div>
                            <div class="timeline-subtext">
                                <strong>Case:</strong> ${escapeHtml(h.clientName)} (${escapeHtml(h.caseNumber)}) | 
                                <strong>Room:</strong> ${escapeHtml(h.courtroom || 'N/A')}
                            </div>
                            ${h.notes ? `<div class="timeline-notes">${escapeHtml(h.notes)}</div>` : ''}
                        </div>
                    </div>
                `).join('');
            } else {
                hearingsTimeline.innerHTML = `
                    <div class="empty-state">
                        <i class="fa-solid fa-calendar-xmark large-icon"></i>
                        <p>No hearings scheduled for the next 7 days.</p>
                    </div>`;
            }

            // Render Critical Reminders
            const remindersList = document.getElementById('dash-reminders-list');
            if (data.reminders && data.reminders.length > 0) {
                remindersList.innerHTML = data.reminders.map(r => `
                    <div class="reminder-item ${r.priority ? r.priority.toLowerCase() : 'medium'} ${r.isOverdue ? 'overdue' : ''}">
                        <div class="reminder-info">
                            <div class="reminder-desc">${escapeHtml(r.description)}</div>
                            <div class="reminder-case">Client: ${escapeHtml(r.clientName)} (${escapeHtml(r.caseNumber)})</div>
                        </div>
                        <div class="reminder-due">${r.isOverdue ? 'OVERDUE' : `Due: ${formatDate(r.dueDate)}`}</div>
                    </div>
                `).join('');
            } else {
                remindersList.innerHTML = `
                    <div class="empty-state">
                        <i class="fa-solid fa-circle-check large-icon" style="color:var(--accent-teal);"></i>
                        <p>All deadlines are clear.</p>
                    </div>`;
            }

        } catch (e) {
            console.error(e);
            showToast('Error loading practice statistics.', 'error');
        }
    }

    // --- CASES DIRECTORY: READ & CREATE ---
    document.getElementById('btn-global-create-case').addEventListener('click', () => openCreateCaseModal());
    document.getElementById('btn-create-case-trigger').addEventListener('click', () => openCreateCaseModal());

    function openCreateCaseModal() {
        // Reset form fields
        document.getElementById('case-input-number').value = '';
        document.getElementById('case-input-client').value = '';
        document.getElementById('case-input-opposing').value = '';
        document.getElementById('case-input-court').value = '';
        document.getElementById('case-input-judge').value = '';
        document.getElementById('case-input-desc').value = '';
        
        createCaseModal.classList.add('active');
    }

    document.getElementById('btn-save-case').addEventListener('click', async () => {
        const caseNumber = document.getElementById('case-input-number').value.trim();
        const clientName = document.getElementById('case-input-client').value.trim();
        const opposingParty = document.getElementById('case-input-opposing').value.trim();
        const caseType = document.getElementById('case-input-type').value;
        const courtName = document.getElementById('case-input-court').value.trim();
        const judgeName = document.getElementById('case-input-judge').value.trim();
        const description = document.getElementById('case-input-desc').value.trim();

        if (!caseNumber || !clientName) {
            showToast('Case number and client name are required.', 'error');
            return;
        }

        const caseData = { caseNumber, clientName, opposingParty, caseType, courtName, judgeName, description };

        try {
            const res = await fetch('/api/cases', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(caseData)
            });

            if (!res.ok) {
                const err = await res.json();
                throw new Error(err.error || 'Failed to save case.');
            }

            showToast('Case file created successfully!', 'success');
            createCaseModal.classList.remove('active');
            
            if (activePage === 'page-cases') {
                loadCasesList();
            } else {
                navigateToPage('page-cases');
            }
        } catch (e) {
            console.error(e);
            showToast(e.message || 'Error creating case.', 'error');
        }
    });

    async function loadCasesList() {
        const searchVal = document.getElementById('case-search-input').value.trim();
        const statusVal = document.getElementById('filter-status').value;

        let url = '/api/cases';
        if (searchVal) url += `?search=${encodeURIComponent(searchVal)}`;

        try {
            const res = await fetch(url);
            if (!res.ok) throw new Error('Failed to retrieve cases.');
            cases = await res.json();

            // Client-side filtering by status
            let filteredCases = cases;
            if (statusVal) {
                filteredCases = cases.filter(c => c.status.toLowerCase() === statusVal.toLowerCase());
            }

            renderCasesGrid(filteredCases);
        } catch (e) {
            console.error(e);
            showToast('Error loading cases.', 'error');
        }
    }

    // Debounced search trigger
    let searchDebounceTimeout;
    document.getElementById('case-search-input').addEventListener('input', () => {
        clearTimeout(searchDebounceTimeout);
        searchDebounceTimeout = setTimeout(loadCasesList, 300);
    });
    document.getElementById('filter-status').addEventListener('change', loadCasesList);

    function renderCasesGrid(casesList) {
        const grid = document.getElementById('cases-grid-container');
        if (casesList.length === 0) {
            grid.innerHTML = `
                <div class="card" style="grid-column: 1/-1; padding: 40px; text-align: center; color: var(--color-text-muted);">
                    <i class="fa-solid fa-folder-open large-icon"></i>
                    <p>No case records found. Click "Add Case" to create your first case file.</p>
                </div>`;
            return;
        }

        grid.innerHTML = casesList.map(c => `
            <div class="case-card card" onclick="viewCaseDetails(${c.id})">
                <div class="case-card-header">
                    <div>
                        <div class="case-card-title">${escapeHtml(c.clientName)}</div>
                        <div class="case-card-number">${escapeHtml(c.caseNumber)}</div>
                    </div>
                    <span class="status-badge ${c.status ? c.status.toLowerCase() : 'active'}">${escapeHtml(c.status || 'Active')}</span>
                </div>
                <div class="case-card-body">
                    <div class="case-details-list">
                        <div class="case-detail-row"><i class="fa-solid fa-landmark"></i> <span>Court: ${escapeHtml(c.courtName || 'Not Specified')}</span></div>
                        <div class="case-detail-row"><i class="fa-solid fa-user-tie"></i> <span>Judge: ${escapeHtml(c.judgeName || 'Not Specified')}</span></div>
                        <div class="case-detail-row"><i class="fa-solid fa-briefcase"></i> <span>Type: ${escapeHtml(c.caseType || 'General Litigation')}</span></div>
                    </div>
                </div>
                <div class="case-card-footer">
                    <span class="view-subtitle"><i class="fa-solid fa-clock"></i> Opened ${new Date(c.createdAt).toLocaleDateString()}</span>
                    <button class="icon-btn btn-small">Open File</button>
                </div>
            </div>
        `).join('');
    }

    // --- CASE DETAILS VIEW: INSPECTOR ---
    window.viewCaseDetails = async function(caseId) {
        activeCaseId = caseId;
        globalHeaderActions.style.display = 'none'; // Hide global add case button

        try {
            const res = await fetch(`/api/cases/${caseId}`);
            if (!res.ok) throw new Error('Failed to load case details.');
            activeCase = await res.json();

            // Render Header Information
            document.getElementById('details-client-name').textContent = activeCase.clientName;
            document.getElementById('details-case-number').textContent = activeCase.caseNumber;
            document.getElementById('details-case-type').textContent = activeCase.caseType || 'General Litigation';
            document.getElementById('details-court-name').textContent = activeCase.courtName || 'Not Specified';
            document.getElementById('details-judge-name').textContent = activeCase.judgeName || 'Not Specified';
            document.getElementById('details-case-description').textContent = activeCase.description || 'No description provided.';
            document.getElementById('case-notes-textarea').value = activeCase.notes || '';
            
            const statusBadge = document.getElementById('details-case-status-badge');
            statusBadge.textContent = activeCase.status || 'Active';
            statusBadge.className = `status-badge ${activeCase.status ? activeCase.status.toLowerCase() : 'active'}`;

            // AI Brief Content Rendering
            const briefBox = document.getElementById('details-ai-brief-box');
            if (activeCase.aiBrief) {
                briefBox.innerHTML = renderMarkdown(activeCase.aiBrief);
            } else {
                briefBox.innerHTML = `
                    <div class="empty-state">
                        <i class="fa-solid fa-robot large-icon"></i>
                        <p>No strategy briefing available yet. Click "Generate Strategy" to let Gemini AI analyze this case file.</p>
                    </div>`;
            }

            // Load all tabs
            loadCaseTasks();
            loadCaseHearings();
            loadCaseEvidence();

            // Swap view pane
            pages.forEach(p => p.classList.remove('active-pane'));
            document.getElementById('page-case-details').classList.add('active-pane');
            viewTitle.textContent = `Case Inspector`;
            viewSubtitle.textContent = `Inspect details and legal assets for client: ${activeCase.clientName}`;

            // Reset Sub tabs to first tab (Tasks)
            switchDetailsTab('details-tab-tasks');

        } catch (e) {
            console.error(e);
            showToast('Error opening case file.', 'error');
        }
    };

    document.getElementById('btn-back-to-cases').addEventListener('click', () => {
        activeCaseId = null;
        activeCase = null;
        navigateToPage('page-cases');
    });

    // Sub-tab switching logic inside details
    const detailsTabBtns = document.querySelectorAll('.details-tab-btn');
    const detailsTabPanes = document.querySelectorAll('.details-tab-pane');

    detailsTabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const targetPaneId = btn.getAttribute('data-details-tab');
            switchDetailsTab(targetPaneId);
        });
    });

    function switchDetailsTab(paneId) {
        detailsTabBtns.forEach(btn => {
            btn.classList.toggle('active', btn.getAttribute('data-details-tab') === paneId);
        });
        detailsTabPanes.forEach(pane => {
            pane.classList.toggle('active', pane.id === paneId);
        });
    }

    // Save Case Notes
    document.getElementById('btn-save-case-notes').addEventListener('click', async () => {
        if (!activeCaseId || !activeCase) return;
        
        const updatedNotes = document.getElementById('case-notes-textarea').value;
        activeCase.notes = updatedNotes;
        
        try {
            const res = await fetch(`/api/cases/${activeCaseId}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(activeCase)
            });
            
            if (!res.ok) throw new Error('Failed to save notes.');
            showToast('Case notes and facts saved successfully!', 'success');
        } catch (e) {
            console.error(e);
            showToast('Error saving notes.', 'error');
        }
    });

    // --- CASE DETAILS: SUB-TAB - TASKS CHECKLIST ---
    async function loadCaseTasks() {
        if (!activeCaseId) return;

        try {
            const res = await fetch(`/api/cases/${activeCaseId}/tasks`);
            if (!res.ok) throw new Error('Failed to load tasks.');
            const tasks = await res.json();

            // Render Checklist
            const listEl = document.getElementById('case-tasks-list');
            if (tasks.length === 0) {
                listEl.innerHTML = `
                    <div class="empty-state" style="padding: 20px;">
                        <i class="fa-solid fa-list-check large-icon"></i>
                        <p>No tasks mapped to this case. Click "Add Task" or use "AI Task Prep" to create case tasks.</p>
                    </div>`;
                updateTaskProgressBar(0, 0);
                return;
            }

            let completedCount = 0;
            listEl.innerHTML = tasks.map(t => {
                const isCompleted = t.status === 'Completed';
                if (isCompleted) completedCount++;

                return `
                    <div class="task-item ${isCompleted ? 'completed' : ''}">
                        <div class="task-checkbox" onclick="toggleTaskStatus(${t.id}, '${t.status}')">
                            <i class="fa-solid fa-check"></i>
                        </div>
                        <div class="task-info-main">
                            <div class="task-desc">${escapeHtml(t.description)}</div>
                            <div class="task-meta">
                                <span>Due: ${formatDate(t.dueDate)}</span>
                                <span>Assignee: ${escapeHtml(t.assignedTo || 'N/A')}</span>
                                <span class="priority-badge ${t.priority.toLowerCase()}">${escapeHtml(t.priority)}</span>
                            </div>
                        </div>
                        <div class="task-actions">
                            <button class="btn-icon-only" onclick="deleteTask(${t.id})" title="Delete Task"><i class="fa-solid fa-trash"></i></button>
                        </div>
                    </div>
                `;
            }).join('');

            updateTaskProgressBar(completedCount, tasks.length);

        } catch (e) {
            console.error(e);
            showToast('Error loading case tasks.', 'error');
        }
    }

    function updateTaskProgressBar(completed, total) {
        const percent = total > 0 ? Math.round((completed / total) * 100) : 0;
        document.getElementById('task-progress-percent').textContent = `${percent}%`;
        document.getElementById('task-progress-bar-fill').style.width = `${percent}%`;
    }

    window.toggleTaskStatus = async function(taskId, currentStatus) {
        const nextStatus = currentStatus === 'Completed' ? 'Pending' : 'Completed';
        
        try {
            // Fetch first to get existing detail
            const tasksListRes = await fetch(`/api/cases/${activeCaseId}/tasks`);
            const tasks = await tasksListRes.json();
            const task = tasks.find(t => t.id === taskId);
            
            if (!task) return;
            task.status = nextStatus;

            const res = await fetch(`/api/tasks/${taskId}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(task)
            });

            if (!res.ok) throw new Error('Failed to update task.');
            loadCaseTasks();
        } catch (e) {
            console.error(e);
            showToast('Error updating task.', 'error');
        }
    };

    window.deleteTask = async function(taskId) {
        if (!confirm('Are you sure you want to delete this task?')) return;
        try {
            const res = await fetch(`/api/tasks/${taskId}`, { method: 'DELETE' });
            if (!res.ok) throw new Error('Failed to delete task.');
            showToast('Task removed.', 'success');
            loadCaseTasks();
        } catch (e) {
            console.error(e);
            showToast('Error deleting task.', 'error');
        }
    };

    // Add Task Button trigger
    document.getElementById('btn-add-case-task').addEventListener('click', () => {
        document.getElementById('task-modal-case-select-group').style.display = 'none';
        document.getElementById('task-input-desc').value = '';
        document.getElementById('task-input-date').value = new Date().toISOString().substring(0, 10);
        document.getElementById('task-input-assign').value = 'Lead Counsel';
        addTaskModal.classList.add('active');
    });

    document.getElementById('btn-save-task').addEventListener('click', async () => {
        const description = document.getElementById('task-input-desc').value.trim();
        const dueDate = document.getElementById('task-input-date').value;
        const assignedTo = document.getElementById('task-input-assign').value.trim();
        const priority = document.getElementById('task-input-priority').value;

        if (!description) {
            showToast('Task description is required.', 'error');
            return;
        }

        const caseId = activeCaseId || document.getElementById('task-input-case-id').value;
        if (!caseId) return;

        const taskData = { description, dueDate, assignedTo, priority, status: 'Pending' };

        try {
            const res = await fetch(`/api/cases/${caseId}/tasks`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(taskData)
            });

            if (!res.ok) throw new Error('Failed to save task.');
            showToast('Task added successfully.', 'success');
            addTaskModal.classList.remove('active');
            
            if (activeCaseId) {
                loadCaseTasks();
            } else {
                navigateToPage('page-dashboard');
            }
        } catch (e) {
            console.error(e);
            showToast('Error creating task.', 'error');
        }
    });

    // ✨ AI Prep suggested tasks
    document.getElementById('btn-ai-suggest-tasks').addEventListener('click', async () => {
        if (!activeCaseId) return;

        setLoadingOverlay(true, 'AI Task Prep Assistant...', 'Analyzing case details to suggest structured checklists.');

        try {
            const res = await fetch(`/api/cases/${activeCaseId}/suggest-tasks`, {
                method: 'POST'
            });

            setLoadingOverlay(false);

            if (!res.ok) {
                const err = await res.json();
                throw new Error(err.error || 'AI Suggestion failed.');
            }

            showToast('AI Task assistant populated checklist!', 'success');
            loadCaseTasks();
        } catch (e) {
            setLoadingOverlay(false);
            console.error(e);
            showToast(e.message || 'AI task generation failed. Configure API key.', 'error');
        }
    });


    // --- CASE DETAILS: SUB-TAB - HEARINGS PLANNER ---
    async function loadCaseHearings() {
        if (!activeCaseId) return;

        try {
            const res = await fetch(`/api/cases/${activeCaseId}/hearings`);
            if (!res.ok) throw new Error('Failed to load hearings.');
            const hearings = await res.json();

            const timelineEl = document.getElementById('case-hearings-timeline');
            if (hearings.length === 0) {
                timelineEl.innerHTML = `
                    <div class="empty-state" style="padding: 20px;">
                        <i class="fa-solid fa-calendar-days large-icon"></i>
                        <p>No hearings scheduled for this case file.</p>
                    </div>`;
                return;
            }

            timelineEl.innerHTML = hearings.map(h => `
                <div class="timeline-item ${h.status === 'Completed' ? 'completed' : 'active'}">
                    <div class="timeline-badge"></div>
                    <div class="timeline-content">
                        <div class="timeline-time">${formatDateTime(h.hearingDate)}</div>
                        <div class="timeline-title">${escapeHtml(h.hearingType || 'Court Date')}</div>
                        <div class="timeline-subtext">
                            <strong>Courtroom:</strong> ${escapeHtml(h.courtroom || 'N/A')} | 
                            <strong>Status:</strong> ${escapeHtml(h.status)}
                        </div>
                        ${h.notes ? `<div class="timeline-notes">${escapeHtml(h.notes)}</div>` : ''}
                        <div style="margin-top: 10px; display: flex; gap: 8px;">
                            ${h.status !== 'Completed' ? `<button class="icon-btn btn-small" onclick="completeHearing(${h.id})">Mark Completed</button>` : ''}
                            <button class="btn btn-secondary btn-small" style="padding:3px 8px; font-size:10px;" onclick="deleteHearing(${h.id})">Delete</button>
                        </div>
                    </div>
                </div>
            `).join('');

        } catch (e) {
            console.error(e);
            showToast('Error loading hearings.', 'error');
        }
    }

    window.completeHearing = async function(hearingId) {
        try {
            const listRes = await fetch(`/api/cases/${activeCaseId}/hearings`);
            const hearings = await listRes.json();
            const h = hearings.find(item => item.id === hearingId);
            if (!h) return;

            h.status = 'Completed';

            const res = await fetch(`/api/hearings/${hearingId}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(h)
            });

            if (!res.ok) throw new Error('Failed to update hearing.');
            loadCaseHearings();
            showToast('Hearing marked completed!', 'success');
        } catch (e) {
            console.error(e);
            showToast('Failed to update hearing.', 'error');
        }
    };

    window.deleteHearing = async function(hearingId) {
        if (!confirm('Delete this hearing date?')) return;
        try {
            const res = await fetch(`/api/hearings/${hearingId}`, { method: 'DELETE' });
            if (!res.ok) throw new Error('Failed to delete.');
            showToast('Hearing schedule deleted.', 'success');
            loadCaseHearings();
        } catch (e) {
            console.error(e);
            showToast('Failed to delete hearing.', 'error');
        }
    };

    // Schedule Hearing Button trigger
    document.getElementById('btn-add-case-hearing').addEventListener('click', () => {
        document.getElementById('hearing-modal-case-select-group').style.display = 'none';
        document.getElementById('hearing-input-date').value = '';
        document.getElementById('hearing-input-type').value = '';
        document.getElementById('hearing-input-courtroom').value = '';
        document.getElementById('hearing-input-notes').value = '';
        scheduleHearingModal.classList.add('active');
    });

    document.getElementById('btn-save-hearing').addEventListener('click', async () => {
        const dateVal = document.getElementById('hearing-input-date').value;
        const type = document.getElementById('hearing-input-type').value.trim();
        const courtroom = document.getElementById('hearing-input-courtroom').value.trim();
        const status = document.getElementById('hearing-input-status').value;
        const notes = document.getElementById('hearing-input-notes').value.trim();

        if (!dateVal) {
            showToast('Hearing date and time are required.', 'error');
            return;
        }

        const caseId = activeCaseId || document.getElementById('hearing-input-case-id').value;
        if (!caseId) return;

        const hearingData = { hearingDate: dateVal, hearingType: type, courtroom, status, notes };

        try {
            const res = await fetch(`/api/cases/${caseId}/hearings`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(hearingData)
            });

            if (!res.ok) throw new Error('Failed to save hearing.');
            showToast('Hearing scheduled successfully.', 'success');
            scheduleHearingModal.classList.remove('active');
            
            if (activeCaseId) {
                loadCaseHearings();
            } else {
                loadGlobalHearingsTimeline();
            }
        } catch (e) {
            console.error(e);
            showToast('Error scheduling hearing.', 'error');
        }
    });


    // --- CASE DETAILS: SUB-TAB - EVIDENCE & DOCUMENT OCR ---
    async function loadCaseEvidence() {
        if (!activeCaseId) return;

        try {
            const res = await fetch(`/api/cases/${activeCaseId}/evidence`);
            if (!res.ok) throw new Error('Failed to load evidence records.');
            const evidence = await res.json();

            const vaultEl = document.getElementById('case-evidence-list');
            if (evidence.length === 0) {
                vaultEl.innerHTML = `
                    <div class="empty-state" style="padding: 20px;">
                        <i class="fa-solid fa-box-open large-icon"></i>
                        <p>No document files uploaded in the case archive.</p>
                    </div>`;
                return;
            }

            vaultEl.innerHTML = evidence.map(e => `
                <div class="evidence-item">
                    <div class="evidence-icon">
                        <i class="fa-solid ${getFileIconClass(e.filename)}"></i>
                    </div>
                    <div class="evidence-info">
                        <div class="evidence-name" title="${escapeHtml(e.filename)}">${escapeHtml(e.filename)}</div>
                        <div class="evidence-summary" title="${escapeHtml(e.summary)}">${escapeHtml(e.summary || 'Summary pending...')}</div>
                    </div>
                    <div class="evidence-actions">
                        <button class="icon-btn btn-small" onclick="viewEvidenceAnalysis(${e.id})">AI Report</button>
                        <button class="btn btn-secondary btn-small" style="padding:4px 8px;" onclick="deleteEvidence(${e.id})" title="Delete"><i class="fa-solid fa-trash"></i></button>
                    </div>
                </div>
            `).join('');

        } catch (e) {
            console.error(e);
            showToast('Error loading evidence repository.', 'error');
        }
    }

    function getFileIconClass(filename) {
        const lower = filename.toLowerCase();
        if (lower.endsWith('.pdf')) return 'fa-file-pdf';
        if (lower.endsWith('.docx')) return 'fa-file-word';
        if (lower.endsWith('.png') || lower.endsWith('.jpg') || lower.endsWith('.jpeg')) return 'fa-file-image';
        return 'fa-file-lines';
    }

    window.deleteEvidence = async function(evidenceId) {
        if (!confirm('Are you sure you want to delete this evidence record?')) return;
        try {
            const res = await fetch(`/api/evidence/${evidenceId}`, { method: 'DELETE' });
            if (!res.ok) throw new Error('Failed to delete evidence.');
            showToast('Evidence document removed from archive.', 'success');
            loadCaseEvidence();
        } catch (e) {
            console.error(e);
            showToast('Failed to delete evidence.', 'error');
        }
    };

    // Drag and Drop Evidence Files Upload logic
    const evidenceDropZone = document.getElementById('evidence-drop-zone');
    const evidenceFileInput = document.getElementById('evidence-file-input');

    ['dragenter', 'dragover'].forEach(eventName => {
        evidenceDropZone.addEventListener(eventName, (e) => {
            e.preventDefault();
            e.stopPropagation();
            evidenceDropZone.classList.add('dragover');
        });
    });

    ['dragleave', 'drop'].forEach(eventName => {
        evidenceDropZone.addEventListener(eventName, (e) => {
            e.preventDefault();
            e.stopPropagation();
            evidenceDropZone.classList.remove('dragover');
        });
    });

    evidenceDropZone.addEventListener('drop', (e) => {
        const dt = e.dataTransfer;
        if (dt.files.length > 0) {
            uploadEvidenceFile(dt.files[0]);
        }
    });

    evidenceDropZone.addEventListener('click', () => evidenceFileInput.click());
    evidenceFileInput.addEventListener('change', (e) => {
        if (e.target.files.length > 0) {
            uploadEvidenceFile(e.target.files[0]);
        }
    });

    async function uploadEvidenceFile(file) {
        if (!activeCaseId) return;

        const allowedExtensions = ['.pdf', '.docx', '.png', '.jpg', '.jpeg'];
        const filename = file.name.toLowerCase();
        const isValid = allowedExtensions.some(ext => filename.endsWith(ext));

        if (!isValid) {
            showToast('Unsupported file type. Upload PDF, DOCX, or images.', 'error');
            return;
        }

        // Active loading pipeline overlay
        setLoadingOverlay(true, 'Extracting Legal Text...', 'Extracting layout patterns and clean document texts.');
        setPipelineStep('step-read', 'active');
        await delay(1000);

        setPipelineStep('step-read', 'completed');
        setPipelineStep('step-clean', 'active');
        updateLoadingStatus('Translating Legalese...', 'Filtering legal patterns and jargon catalogs.');
        await delay(1000);

        setPipelineStep('step-clean', 'completed');
        setPipelineStep('step-ai', 'active');
        updateLoadingStatus('AI Document Analysis...', 'Querying Gemini Deep-Read to extract facts, predictions, and risks.');

        const formData = new FormData();
        formData.append('file', file);

        const languageSelect = document.getElementById('evidence-language-select');
        const language = languageSelect ? languageSelect.value : 'English';

        try {
            const res = await fetch(`/api/cases/${activeCaseId}/evidence?language=${encodeURIComponent(language)}`, {
                method: 'POST',
                body: formData
            });

            setLoadingOverlay(false);

            if (!res.ok) {
                const err = await res.json();
                throw new Error(err.error || 'Server error uploading file.');
            }

            const data = await res.json();
            showToast('Document analyzed and stored in vault!', 'success');
            
            // Reload evidence tab list
            loadCaseEvidence();

            // If the AI updated case headers (like docket number) because they were temp, reload Case Details card
            if (data.caseUpdated) {
                showToast('Case metadata auto-updated from document header!', 'success');
                viewCaseDetails(activeCaseId);
            }

        } catch (e) {
            setLoadingOverlay(false);
            console.error(e);
            showToast(e.message || 'Failed to upload/analyze evidence. Configure API key.', 'error');
        }
    }


    // --- EVIDENCE DOCUMENT: TABS ANALYSIS DISPLAY OVERLAY MODAL ---
    window.viewEvidenceAnalysis = async function(evidenceId) {
        try {
            const res = await fetch(`/api/evidence/${evidenceId}`);
            if (!res.ok) throw new Error('Failed to fetch analysis details.');
            const data = await res.json();

            activeEvidenceAnalysis = data; // Store globally in state

            // Populate Modal Headers
            document.getElementById('analysis-filename').textContent = data.filename;
            document.getElementById('analysis-filetype').textContent = data.fileType.split('/')[1].toUpperCase();

            const result = data.analysis;

            // Simple Summary Tab
            const summaryContent = document.getElementById('summary-content');
            summaryContent.innerHTML = result.summary.split('\n\n').map(p => `<p>${escapeHtml(p)}</p>`).join('');

            // Key facts Tab
            const factsContent = document.getElementById('facts-content');
            if (result.keyFacts && result.keyFacts.length > 0) {
                factsContent.innerHTML = result.keyFacts.map(fact => `
                    <div class="fact-item">
                        <i class="fa-solid fa-circle-check fact-check-icon"></i>
                        <span class="fact-text">${escapeHtml(fact)}</span>
                    </div>
                `).join('');
            } else {
                factsContent.innerHTML = '<p class="text-center text-secondary">No key facts extracted.</p>';
            }

            // Outcome & Verdict Tab
            if (result.outcome) {
                document.getElementById('meta-bail').textContent = result.outcome.bailStatus || 'Not Evaluated';
                document.getElementById('meta-appeal').textContent = result.outcome.appealStatus || 'Not Evaluated';
                document.getElementById('meta-penalty').textContent = result.outcome.penalty || 'Not Evaluated';
                
                const colorMap = { 'Granted': '#14b8a6', 'Accepted': '#14b8a6', 'Rejected': '#ec4899', 'Not Applicable': '#64748b' };
                document.getElementById('meta-bail').style.color = colorMap[result.outcome.bailStatus] || '';
                document.getElementById('meta-appeal').style.color = colorMap[result.outcome.appealStatus] || '';

                document.getElementById('verdict-content').innerHTML = `<p>${escapeHtml(result.outcome.finalVerdict || 'No final outcome details.')}</p>`;
            }

            // Metadata Card Profile inside document tab
            if (result.metadata) {
                document.getElementById('meta-case-number').textContent = result.metadata.caseNumber || 'Not Specified';
                document.getElementById('meta-judge-name').textContent = result.metadata.judgeName || 'Not Specified';
                document.getElementById('meta-court-name').textContent = result.metadata.courtName || 'Not Specified';
                document.getElementById('meta-petitioner').textContent = result.metadata.petitioner || 'Not Specified';
                document.getElementById('meta-respondent').textContent = result.metadata.respondent || 'Not Specified';
                
                document.getElementById('meta-dates-container').innerHTML = result.metadata.importantDates && result.metadata.importantDates.length > 0
                    ? result.metadata.importantDates.map(d => `<span class="meta-badge">${escapeHtml(d)}</span>`).join('')
                    : '<span class="view-subtitle">Not Specified</span>';

                document.getElementById('meta-sections-container').innerHTML = result.metadata.sectionsArticles && result.metadata.sectionsArticles.length > 0
                    ? result.metadata.sectionsArticles.map(s => `<span class="meta-badge provision">${escapeHtml(s)}</span>`).join('')
                    : '<span class="view-subtitle">Not Specified</span>';
            }

            // Jargon Glossary
            const jargonContent = document.getElementById('jargon-content');
            if (result.jargonBuster && result.jargonBuster.length > 0) {
                jargonContent.innerHTML = result.jargonBuster.map(item => `
                    <div class="jargon-card glassmorphic-inset">
                        <div class="jargon-term">
                            <i class="fa-solid fa-circle-info"></i>
                            <span>${escapeHtml(item.term)}</span>
                        </div>
                        <div class="jargon-definition">${escapeHtml(item.definition)}</div>
                    </div>
                `).join('');
            } else {
                jargonContent.innerHTML = '<p class="text-center text-secondary">No complex legal jargon terms identified.</p>';
            }

            // Risk Analysis
            const renderRiskList = (listId, items, emptyMsg) => {
                const ul = document.getElementById(listId);
                if (items && items.length > 0) {
                    ul.innerHTML = items.map(item => `<li style="margin-bottom: 8px;">${escapeHtml(item)}</li>`).join('');
                } else {
                    ul.innerHTML = `<li><span class="text-secondary">${emptyMsg}</span></li>`;
                }
            };
            if (result.riskAnalysis) {
                renderRiskList('risk-weak', result.riskAnalysis.weakArguments, 'No weak arguments detected.');
                renderRiskList('risk-missing', result.riskAnalysis.missingEvidence, 'No missing evidence detected.');
                renderRiskList('risk-sections', result.riskAnalysis.riskySections, 'No risky sections detected.');
            }

            // Original Source Content
            document.getElementById('original-content').value = result.originalText || '[No OCR text captured]';

            // Reset tab selectors in document modal
            switchAnalysisTab('tab-summary');

            // Open Modal
            evidenceAnalysisModal.classList.add('active');

        } catch (e) {
            console.error(e);
            showToast('Error displaying document AI report.', 'error');
        }
    };

    // Sub document tab routing
    const docTabBtns = evidenceAnalysisModal.querySelectorAll('.tab-btn');
    const docTabPanes = evidenceAnalysisModal.querySelectorAll('.tab-pane');

    docTabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const tabId = btn.getAttribute('data-tab');
            switchAnalysisTab(tabId);
        });
    });

    function switchAnalysisTab(tabId) {
        docTabBtns.forEach(btn => {
            btn.classList.toggle('active', btn.getAttribute('data-tab') === tabId);
        });
        docTabPanes.forEach(pane => {
            pane.classList.toggle('active', pane.id === tabId);
        });
    }

    // Download raw file click
    document.getElementById('btn-download-raw').addEventListener('click', () => {
        if (!activeEvidenceAnalysis) return;
        window.open(`/api/evidence/${activeEvidenceAnalysis.id}/download`, '_blank');
    });

    // Copy summary report to clipboard
    document.getElementById('btn-copy-summary').addEventListener('click', () => {
        if (!activeEvidenceAnalysis) return;
        
        const result = activeEvidenceAnalysis.analysis;
        const factsText = result.keyFacts.map(f => `* ${f}`).join('\n');
        const jargonText = result.jargonBuster.map(j => `- ${j.term}: ${j.definition}`).join('\n');
        const risksText = `Weak: ${(result.riskAnalysis.weakArguments || []).join(', ')}\nMissing: ${(result.riskAnalysis.missingEvidence || []).join(', ')}\nRisky: ${(result.riskAnalysis.riskySections || []).join(', ')}`;

        const fullClipText = `LEXFLOW AI EVIDENCE BRIEFING\n` +
            `Document: ${activeEvidenceAnalysis.filename}\n\n` +
            `SUMMARY:\n${result.summary}\n\n` +
            `KEY FACTS:\n${factsText}\n\n` +
            `VERDICT DETAILS:\n${result.outcome.finalVerdict}\n\n` +
            `JARGON EXPLAINED:\n${jargonText}\n\n` +
            `LEGAL EXPOSURES:\n${risksText}`;

        navigator.clipboard.writeText(fullClipText).then(() => {
            showToast('Report copied to clipboard.', 'success');
        }).catch(() => {
            showToast('Clipboard copy failed.', 'error');
        });
    });

    // Generate jsPDF Report
    document.getElementById('btn-download-pdf').addEventListener('click', () => {
        if (!activeEvidenceAnalysis) return;

        try {
            const { jsPDF } = window.jspdf;
            const doc = new jsPDF();
            const pageWidth = doc.internal.pageSize.width;
            const margin = 20;
            const maxWidth = pageWidth - (margin * 2);
            let cursorY = 20;

            const printText = (text, size, style = 'normal', color = [15, 23, 42]) => {
                doc.setFont('Helvetica', style);
                doc.setFontSize(size);
                doc.setTextColor(color[0], color[1], color[2]);
                const lines = doc.splitTextToSize(text, maxWidth);
                const blockHeight = lines.length * (size * 0.45);

                if (cursorY + blockHeight > doc.internal.pageSize.height - 20) {
                    doc.addPage();
                    cursorY = 20;
                }
                doc.text(lines, margin, cursorY);
                cursorY += blockHeight + 4;
            };

            const printDivider = () => {
                doc.setDrawColor(226, 232, 240);
                doc.setLineWidth(0.5);
                doc.line(margin, cursorY, pageWidth - margin, cursorY);
                cursorY += 10;
            };

            const result = activeEvidenceAnalysis.analysis;

            // Report Header
            printText('LexFlow AI - Legal Evidence Report', 18, 'bold', [99, 102, 241]);
            printText(`Document Reference: ${activeEvidenceAnalysis.filename}`, 10, 'italic', [100, 116, 139]);
            cursorY += 5;
            printDivider();

            // Case metadata
            if (result.metadata) {
                printText('Extracted Document Metadata', 13, 'bold', [6, 182, 212]);
                cursorY += 2;
                printText(`Docket Number: ${result.metadata.caseNumber || 'N/A'}`, 10, 'normal');
                printText(`Court Juris: ${result.metadata.courtName || 'N/A'}`, 10, 'normal');
                printText(`Presiding Judge: ${result.metadata.judgeName || 'N/A'}`, 10, 'normal');
                printText(`Petitioner: ${result.metadata.petitioner || 'N/A'}`, 10, 'normal');
                printText(`Respondent: ${result.metadata.respondent || 'N/A'}`, 10, 'normal');
                cursorY += 4;
                printDivider();
            }

            // Summary
            printText('1. Document Plain Summary', 13, 'bold');
            cursorY += 2;
            printText(result.summary, 10, 'normal');
            cursorY += 5;

            // Key facts
            printText('2. Critical Facts Extracted', 13, 'bold');
            cursorY += 2;
            if (result.keyFacts && result.keyFacts.length > 0) {
                result.keyFacts.forEach(fact => printText(`• ${fact}`, 10, 'normal'));
            } else {
                printText('None listed.', 10, 'normal');
            }
            cursorY += 5;

            // Verdict
            printText('3. Court Verdict Prediction', 13, 'bold');
            cursorY += 2;
            if (result.outcome) {
                printText(`Bail Status: ${result.outcome.bailStatus}`, 10, 'bold', [6, 182, 212]);
                printText(`Appeal Status: ${result.outcome.appealStatus}`, 10, 'bold', [6, 182, 212]);
                printText(`Penalty: ${result.outcome.penalty}`, 10, 'bold', [6, 182, 212]);
                printText(result.outcome.finalVerdict, 10, 'normal');
            }
            cursorY += 5;

            // Risks
            if (result.riskAnalysis) {
                printText('4. Legal Vulnerability Review', 13, 'bold', [239, 68, 68]);
                cursorY += 2;
                printText('Weak Arguments:', 11, 'bold');
                result.riskAnalysis.weakArguments.forEach(item => printText(`- ${item}`, 10, 'normal'));
                cursorY += 2;
                printText('Missing Proofs:', 11, 'bold');
                result.riskAnalysis.missingEvidence.forEach(item => printText(`- ${item}`, 10, 'normal'));
                cursorY += 2;
                printText('Ambiguous/Risky Clauses:', 11, 'bold');
                result.riskAnalysis.riskySections.forEach(item => printText(`- ${item}`, 10, 'normal'));
            }

            doc.save(`${activeEvidenceAnalysis.filename.replace(/\.[^/.]+$/, "")}_report.pdf`);
            showToast('PDF report generated.', 'success');

        } catch (e) {
            console.error(e);
            showToast('Failed to compile PDF report.', 'error');
        }
    });


    // --- CASE BRIEFING: STRATEGY GENERATION ---
    document.getElementById('btn-generate-ai-brief').addEventListener('click', async () => {
        if (!activeCaseId) return;

        setLoadingOverlay(true, 'AI Strategist Thinking...', 'Reviewing timelines, checklist items, and files to assemble a Case Brief.');

        try {
            const res = await fetch(`/api/cases/${activeCaseId}/brief`, {
                method: 'POST'
            });

            setLoadingOverlay(false);

            if (!res.ok) {
                const err = await res.json();
                throw new Error(err.error || 'Brief generation failed.');
            }

            const data = await res.json();
            document.getElementById('details-ai-brief-box').innerHTML = renderMarkdown(data.brief);
            showToast('AI practice strategy brief updated!', 'success');

        } catch (e) {
            setLoadingOverlay(false);
            console.error(e);
            showToast(e.message || 'Strategy brief failed. Check the server AI configuration.', 'error');
        }
    });


    // --- HEARINGS MASTER CALENDAR & TIMELINE ---
    document.getElementById('btn-dash-schedule-hearing').addEventListener('click', () => openGlobalHearingModal());
    document.getElementById('btn-hearings-view-schedule').addEventListener('click', () => openGlobalHearingModal());

    async function openGlobalHearingModal() {
        // Fetch active cases to fill case dropdown
        try {
            const res = await fetch('/api/cases');
            const casesList = await res.json();
            const selectEl = document.getElementById('hearing-input-case-id');
            
            if (casesList.length === 0) {
                showToast('You must create a case file first.', 'error');
                return;
            }

            selectEl.innerHTML = casesList.map(c => `
                <option value="${c.id}">${escapeHtml(c.clientName)} (${escapeHtml(c.caseNumber)})</option>
            `).join('');

            document.getElementById('hearing-modal-case-select-group').style.display = 'block';
            
            // Clear other fields
            document.getElementById('hearing-input-date').value = '';
            document.getElementById('hearing-input-type').value = '';
            document.getElementById('hearing-input-courtroom').value = '';
            document.getElementById('hearing-input-notes').value = '';

            scheduleHearingModal.classList.add('active');
        } catch (e) {
            console.error(e);
            showToast('Failed to retrieve cases list.', 'error');
        }
    }

    async function loadGlobalHearingsTimeline() {
        try {
            const res = await fetch('/api/stats');
            const data = await res.json();

            const timeline = document.getElementById('hearings-master-timeline');
            if (data.upcomingHearings && data.upcomingHearings.length > 0) {
                timeline.innerHTML = data.upcomingHearings.map(h => `
                    <div class="timeline-item active">
                        <div class="timeline-badge"></div>
                        <div class="timeline-content">
                            <div class="timeline-time">${formatDateTime(h.date)}</div>
                            <div class="timeline-title">${escapeHtml(h.type || 'Court Date')}</div>
                            <div class="timeline-subtext">
                                <strong>Case Client:</strong> ${escapeHtml(h.clientName)} (${escapeHtml(h.caseNumber)}) | 
                                <strong>Courtroom:</strong> ${escapeHtml(h.courtroom || 'N/A')}
                            </div>
                            ${h.notes ? `<div class="timeline-notes">${escapeHtml(h.notes)}</div>` : ''}
                        </div>
                    </div>
                `).join('');
            } else {
                timeline.innerHTML = `
                    <div class="empty-state">
                        <i class="fa-solid fa-calendar-xmark large-icon"></i>
                        <p>No court hearings scheduled in the registry.</p>
                    </div>`;
            }
        } catch (e) {
            console.error(e);
            showToast('Error loading master timeline.', 'error');
        }
    }

    // --- REMINDERS MASTER LIST ---
    async function loadGlobalReminders() {
        try {
            const res = await fetch('/api/stats');
            const data = await res.json();

            const listEl = document.getElementById('reminders-master-list');
            if (data.reminders && data.reminders.length > 0) {
                listEl.innerHTML = data.reminders.map(r => `
                    <div class="reminder-item ${r.priority ? r.priority.toLowerCase() : 'medium'} ${r.isOverdue ? 'overdue' : ''}">
                        <div class="reminder-info">
                            <div class="reminder-desc">${escapeHtml(r.description)}</div>
                            <div class="reminder-case">Client Case File: ${escapeHtml(r.clientName)} (${escapeHtml(r.caseNumber)})</div>
                        </div>
                        <div class="reminder-due">${r.isOverdue ? 'OVERDUE' : `Deadline: ${formatDate(r.dueDate)}`}</div>
                    </div>
                `).join('');
            } else {
                listEl.innerHTML = `
                    <div class="empty-state">
                        <i class="fa-solid fa-bell-slash large-icon"></i>
                        <p>All prep deadlines clear. No alerts pending.</p>
                    </div>`;
            }
        } catch (e) {
            console.error(e);
            showToast('Error loading deadlines center.', 'error');
        }
    }


    // --- SYSTEM UTILITIES ---

    function setLoadingOverlay(visible, title = 'Reading document...', subtitle = 'Please wait...') {
        if (visible) {
            document.getElementById('loading-title').textContent = title;
            document.getElementById('loading-subtitle').textContent = subtitle;
            
            // Reset loading pipeline dots
            document.querySelectorAll('#loading-overlay .pipeline-step').forEach(step => {
                step.className = 'pipeline-step';
            });

            loadingOverlay.classList.add('active');
        } else {
            loadingOverlay.classList.remove('active');
        }
    }

    function setPipelineStep(stepId, state) {
        const step = document.getElementById(stepId);
        if (step) {
            step.classList.remove('active', 'completed');
            step.classList.add(state);
        }
    }

    function updateLoadingStatus(title, subtitle) {
        document.getElementById('loading-title').textContent = title;
        document.getElementById('loading-subtitle').textContent = subtitle;
    }

    function delay(ms) {
        return new Promise(resolve => setTimeout(resolve, ms));
    }

    function formatDateTime(dateTimeStr) {
        if (!dateTimeStr) return 'N/A';
        try {
            const date = new Date(dateTimeStr);
            return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) + ' at ' + 
                   date.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
        } catch (e) {
            return dateTimeStr;
        }
    }

    function formatDate(dateStr) {
        if (!dateStr) return 'N/A';
        try {
            const date = new Date(dateStr + 'T00:00:00');
            return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
        } catch (e) {
            return dateStr;
        }
    }

    function escapeHtml(text) {
        if (!text) return '';
        const map = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;' };
        return text.replace(/[&<>"']/g, m => map[m]);
    }

    // Simple markdown to HTML parser for rendering the AI Brief
    function renderMarkdown(md) {
        if (!md) return '';
        let html = md;
        
        // Escape HTML tags to prevent XSS
        html = escapeHtml(html);

        // Convert double bold stars
        html = html.replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>');

        // Convert bullet points (lines starting with * or -)
        html = html.replace(/^\s*[\*\-]\s+(.*?)$/gm, '<li>$1</li>');
        // Wrap adjacent li elements in ul
        html = html.replace(/(<li>.*?<\/li>)+/g, '<ul>$&</ul>');

        // Convert Headers (#, ##, ###)
        html = html.replace(/^\s*###\s+(.*?)$/gm, '<h3>$1</h3>');
        html = html.replace(/^\s*##\s+(.*?)$/gm, '<h2>$1</h2>');
        html = html.replace(/^\s*#\s+(.*?)$/gm, '<h1>$1</h1>');

        // Convert line breaks to paragraphs
        html = html.split('\n\n').map(p => {
            if (p.trim().startsWith('<h') || p.trim().startsWith('<u')) return p;
            return `<p>${p}</p>`;
        }).join('');

        return html;
    }
});
