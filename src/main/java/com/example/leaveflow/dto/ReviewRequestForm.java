package com.example.leaveflow.dto;

import jakarta.validation.constraints.Size;

public class ReviewRequestForm {

    @Size(max = 500, message = "Manager comment cannot exceed 500 characters")
    private String managerComment;

    public ReviewRequestForm() {
    }

    public ReviewRequestForm(String managerComment) {
        this.managerComment = managerComment;
    }

    public String getManagerComment() {
        return managerComment;
    }

    public void setManagerComment(String managerComment) {
        this.managerComment = managerComment;
    }
}
