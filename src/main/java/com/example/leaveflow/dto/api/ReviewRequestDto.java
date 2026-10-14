package com.example.leaveflow.dto.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ReviewRequestDto {

    public enum ReviewAction {
        APPROVE,
        REJECT
    }

    @NotNull(message = "Review action (APPROVE or REJECT) is required.")
    private ReviewAction action;

    @Size(max = 500, message = "Manager comment cannot exceed 500 characters.")
    private String managerComment;

    public ReviewRequestDto() {
    }

    public ReviewAction getAction() {
        return action;
    }

    public void setAction(ReviewAction action) {
        this.action = action;
    }

    public String getManagerComment() {
        return managerComment;
    }

    public void setManagerComment(String managerComment) {
        this.managerComment = managerComment;
    }
}
