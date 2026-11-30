package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotNull;

public class BlockerRequest {

    @NotNull(message = "blockerId must not be null")
    private Long blockerId;

    public BlockerRequest() {
    }

    public Long getBlockerId() {
        return blockerId;
    }

    public void setBlockerId(Long blockerId) {
        this.blockerId = blockerId;
    }
}
