document.addEventListener('DOMContentLoaded', function() {
    var confirmModal = null;
    var pendingForm = null;

    // Create modal HTML and append to body
    var modalHtml =
        '<div class="modal fade" id="confirmModal" tabindex="-1" aria-labelledby="confirmModalTitle" aria-describedby="confirmModalMessage">' +
            '<div class="modal-dialog modal-dialog-centered">' +
                '<div class="modal-content">' +
                    '<div class="modal-header border-0">' +
                        '<h2 class="modal-title fs-5" id="confirmModalTitle">' +
                            '<i class="bi bi-exclamation-triangle text-warning me-2" aria-hidden="true"></i>Confirm Action' +
                        '</h2>' +
                        '<button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>' +
                    '</div>' +
                    '<div class="modal-body" id="confirmModalMessage"></div>' +
                    '<div class="modal-footer border-0">' +
                        '<button type="button" class="btn btn-secondary" data-bs-dismiss="modal">Cancel</button>' +
                        '<button type="button" class="btn btn-danger" id="confirmModalYes">' +
                            '<i class="bi bi-check-lg me-1" aria-hidden="true"></i>Yes, Delete' +
                        '</button>' +
                    '</div>' +
                '</div>' +
            '</div>' +
        '</div>';

    document.body.insertAdjacentHTML('beforeend', modalHtml);
    confirmModal = new bootstrap.Modal(document.getElementById('confirmModal'));

    // Handle confirm button click
    document.getElementById('confirmModalYes').addEventListener('click', function() {
        if (pendingForm) {
            pendingForm.submit();
        }
    });

    // Attach to all forms with data-confirm
    document.querySelectorAll('form[data-confirm]').forEach(function(form) {
        form.addEventListener('submit', function(event) {
            event.preventDefault();
            pendingForm = form;
            var message = form.getAttribute('data-confirm');
            document.getElementById('confirmModalMessage').textContent = message;
            document.getElementById('confirmModalYes').textContent = form.dataset.submit || 'Delete';
            confirmModal.show(form.querySelector('button'));
        });
    });
});
