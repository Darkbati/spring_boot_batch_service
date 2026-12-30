package com.gilbert.spring_boot_batch_service.dto;

import lombok.Data;

@Data
public class BatchData {
    private Long id;
    private String name;
    private Integer processed;
}