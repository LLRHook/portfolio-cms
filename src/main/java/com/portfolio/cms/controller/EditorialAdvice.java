package com.portfolio.cms.controller;

import com.portfolio.cms.exception.EditorialConflict;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@ControllerAdvice(assignableTypes = {AdminController.class, PublishingController.class})
public class EditorialAdvice {

    @ExceptionHandler(EditorialConflict.class)
    public String conflict(EditorialConflict conflict, RedirectAttributes messages) {
        messages.addFlashAttribute("error", conflict.getMessage());
        return "redirect:/admin/pages";
    }
}
