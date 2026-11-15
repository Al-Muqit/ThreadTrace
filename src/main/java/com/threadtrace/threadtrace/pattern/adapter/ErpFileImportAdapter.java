package com.threadtrace.threadtrace.pattern.adapter;

import java.io.InputStream;
import java.util.List;

public interface ErpFileImportAdapter {

    boolean supports(String filename);

    List<StandardizedImportRow> parse(InputStream inputStream) throws Exception;
}