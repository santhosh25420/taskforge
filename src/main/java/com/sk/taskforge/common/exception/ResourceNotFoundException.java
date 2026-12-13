package com.sk.taskforge.common.exception;

import java.util.UUID;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String type, UUID id) {
        super(type + " not found with id: " + id);
    }
}
