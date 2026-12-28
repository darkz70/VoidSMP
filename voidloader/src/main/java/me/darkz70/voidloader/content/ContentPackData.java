package me.darkz70.voidloader.content;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** An immutable-by-convention collection of files belonging to one delivered pack. */
public record ContentPackData(Map<String, byte[]> files) {

    public ContentPackData {
        Objects.requireNonNull(files, "files");
        files = Collections.unmodifiableMap(new LinkedHashMap<>(files));
    }

    public byte[] get(String path) {
        return files.get(path);
    }
}
