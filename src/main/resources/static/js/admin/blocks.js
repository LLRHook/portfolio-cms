/**
 * Blocks management page script
 * Handles block type selection, field visibility, and form validation
 */
(function() {
    'use strict';

    function updateBlockForm() {
        var blockType = document.getElementById('blockType');
        if (!blockType) return;

        var type = blockType.value;

        // Hide all field groups
        document.querySelectorAll('.block-fields').forEach(function(el) {
            el.style.display = 'none';
        });

        // Show relevant fields
        if (type === 'HERO') {
            document.getElementById('heroFields').style.display = 'block';
        } else if (type === 'TEXT') {
            document.getElementById('textFields').style.display = 'block';
        } else if (type === 'IMAGE') {
            document.getElementById('imageFields').style.display = 'block';
        }

        // Enable/disable submit button
        var submitBtn = document.getElementById('submitBtn');
        if (submitBtn) {
            submitBtn.disabled = !type;
        }
    }

    // Initialize on page load
    document.addEventListener('DOMContentLoaded', function() {
        updateBlockForm();

        var blockType = document.getElementById('blockType');
        if (blockType) {
            blockType.addEventListener('change', updateBlockForm);
        }
    });
})();
