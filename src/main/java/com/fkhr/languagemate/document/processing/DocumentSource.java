package com.fkhr.languagemate.document.processing;

import java.io.IOException;
import java.io.InputStream;

public interface DocumentSource {
    InputStream openStream(String sourceId) throws IOException;
}
