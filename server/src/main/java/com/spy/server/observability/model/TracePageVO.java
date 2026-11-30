package com.spy.server.observability.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TracePageVO {
    private long total;

    @Builder.Default
    private List<TraceSummaryVO> records = new ArrayList<>();
}
