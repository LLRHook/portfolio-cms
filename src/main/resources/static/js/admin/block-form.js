/**
 * Block edit form script
 * Handles block type changes and field visibility
 */
(function() {
    'use strict';

    function updateBlockFields() {
        var blockType = document.getElementById('blockType');
        if (!blockType) return;

        // Hide all field groups
        document.querySelectorAll('.block-fields').forEach(function(el) {
            el.style.display = 'none';
        });

        // Show relevant fields
        var type = blockType.value;
        if (type === 'HERO') {
            document.getElementById('heroFields').style.display = 'block';
        } else if (type === 'TEXT') {
            document.getElementById('textFields').style.display = 'block';
        } else if (type === 'IMAGE') {
            document.getElementById('imageFields').style.display = 'block';
        }
    }

    document.addEventListener('DOMContentLoaded', function() {
        var blockType = document.getElementById('blockType');
        if (blockType) {
            blockType.addEventListener('change', updateBlockFields);
        }
    });
})();
