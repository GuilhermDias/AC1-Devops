package org.example.ac1devops.progression.api;

import java.util.List;

public record ColaboradorPageDTO(
        List<ColaboradorDTO> items,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
