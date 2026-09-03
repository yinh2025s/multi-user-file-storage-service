package com.vtfilestorage.ai;

public interface DocumentAnalyzer {

    DocumentAnalysis analyze(String text);

    double[] embed(String text);
}
