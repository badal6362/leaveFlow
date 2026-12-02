/* LeaveFlow - Shared Accessible UI Behaviors */
(function () {
    'use strict';

    // 1. Dismissible alert banners
    document.addEventListener('click', function (event) {
        const closeBtn = event.target.closest('[data-dismiss-alert]');
        if (!closeBtn) return;
        const alertEl = closeBtn.closest('.app-alert');
        if (alertEl) {
            alertEl.remove();
        }
    });

    // 2. Password visibility toggles
    document.addEventListener('click', function (event) {
        const toggleBtn = event.target.closest('[data-password-toggle]');
        if (!toggleBtn) return;
        const targetId = toggleBtn.getAttribute('data-password-toggle');
        const input = document.getElementById(targetId);
        if (!input) return;

        const isHidden = input.type === 'password';
        input.type = isHidden ? 'text' : 'password';
        toggleBtn.setAttribute('aria-pressed', String(isHidden));
        toggleBtn.setAttribute('aria-label', isHidden ? 'Hide password' : 'Show password');
        toggleBtn.textContent = isHidden ? 'Hide' : 'Show';
    });

    // 3. Native <dialog> confirmation modal for forms with [data-confirm]
    const dialog = document.getElementById('lf-confirm-dialog');
    if (dialog) {
        const titleEl = document.getElementById('lf-confirm-title');
        const messageEl = document.getElementById('lf-confirm-message');
        const confirmBtn = document.getElementById('lf-confirm-submit');
        let pendingForm = null;

        document.addEventListener('submit', function (event) {
            const form = event.target;
            if (!(form instanceof HTMLFormElement)) return;
            const confirmMsg = form.getAttribute('data-confirm');
            if (!confirmMsg || form.dataset.confirmed === 'true') {
                return;
            }

            event.preventDefault();
            pendingForm = form;

            const customTitle = form.getAttribute('data-confirm-title') || 'Confirm action';
            const customLabel = form.getAttribute('data-confirm-label') || 'Confirm';
            const variant = form.getAttribute('data-confirm-variant') || 'primary';

            if (titleEl) titleEl.textContent = customTitle;
            if (messageEl) messageEl.textContent = confirmMsg;
            if (confirmBtn) {
                confirmBtn.textContent = customLabel;
                confirmBtn.className = 'btn btn-sm ' + (variant === 'danger' ? 'btn-danger' : 'btn-primary');
            }

            if (typeof dialog.showModal === 'function') {
                dialog.showModal();
            } else if (window.confirm(confirmMsg)) {
                form.dataset.confirmed = 'true';
                form.requestSubmit ? form.requestSubmit() : form.submit();
            }
        });

        dialog.addEventListener('close', function () {
            const choice = dialog.returnValue;
            dialog.returnValue = '';
            if (choice === 'confirm' && pendingForm) {
                const formToSubmit = pendingForm;
                pendingForm = null;
                formToSubmit.dataset.confirmed = 'true';

                const submitter = formToSubmit.querySelector('button[type="submit"], input[type="submit"]');
                if (submitter) {
                    submitter.disabled = true;
                }
                formToSubmit.submit();
            } else {
                pendingForm = null;
            }
        });
    }
})();
