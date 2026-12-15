package com.axonivy.utils.dmn.rule.engine.utils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** What was read from files, read again once the time of modification or the size of a file changed. */
public final class FileCache<T> {

  @FunctionalInterface
  public interface Reader<T> {
    T read(Path file) throws IOException;
  }

  private record Entry<T>(FileTime modified, long size, T content) {}

  private final Map<Path, Entry<T>> entries = new ConcurrentHashMap<>();

  public T get(Path file, Reader<T> reader) throws IOException {
    FileTime modified = Files.getLastModifiedTime(file);
    long size = Files.size(file);
    Entry<T> cached = entries.get(file);
    if (cached == null || !cached.modified().equals(modified) || cached.size() != size) {
      cached = new Entry<>(modified, size, reader.read(file));
      entries.put(file, cached);
    }
    return cached.content();
  }

  public void forget(Path file) {
    entries.remove(file);
  }
}
