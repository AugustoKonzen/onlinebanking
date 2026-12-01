package com.augustokonzen.onlinebanking.transfer;

import java.util.List;

public record MovementPageResponse(
        List<MovementResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
