package com.vtfilestorage.ai;

import java.util.List;

public record DocumentAnalysis(
        String summary,
        List<String> tags,
        double[] embedding
) {
}
