package com.axonivy.utils.dmn.rule.engine.dmn;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import com.axonivy.utils.dmn.rule.engine.dmn.internal.DmnHash;
import com.axonivy.utils.dmn.rule.engine.dmn.internal.ProjectRoot;
import com.axonivy.utils.dmn.rule.engine.utils.FileCache;

import ch.ivyteam.ivy.application.app.Application;
import ch.ivyteam.ivy.application.project.Project;
import ch.ivyteam.ivy.environment.Ivy;

public final class ProjectDmnFiles {

  public static final String DMN_FOLDER = "dmn";
  public static final String DMN_EXTENSION = ".dmn";
  private static final int MAX_DEPTH = 8;
  private static final long LISTING_TTL_MILLIS = 3000;
  /** They hold copies, not sources; hidden folders are skipped too. */
  private static final Set<String> IGNORED_FOLDERS = Set.of("target", "classes", "node_modules");

  private interface Errors {
    String UNREADABLE = "Cannot read %s";
  }

  private interface Logs {
    String UNLISTABLE = "Cannot list the .dmn files of project %s";
  }

  /**
   * @param model the file name without extension
   * @param application e.g. "invoice-app v3"
   */
  public record DmnFile(String model, Path path, String project, String projectVersion, String application) {

    public String relativePath(Path projectDirectory) {
      return projectDirectory.relativize(path).toString().replace('\\', '/');
    }
  }

  /**
   * @param hash ignores line endings
   * @param info null if the file cannot be parsed
   */
  public record LoadedDmn(DmnFile file, String content, String hash, DmnModelInfo info, String parseError) {}

  private record Listing(long loadedAt, List<DmnFile> files) {}

  private static final Map<Long, Listing> LISTINGS = new ConcurrentHashMap<>();
  private static final FileCache<LoadedDmn> CONTENTS = new FileCache<>();

  private ProjectDmnFiles() {}

  /** The files of the project and its required projects; the project's own win on equal names. */
  public static List<DmnFile> list(Project project) {
    if (project == null) {
      return List.of();
    }
    var cached = LISTINGS.get(project.id());
    if (cached != null && System.currentTimeMillis() - cached.loadedAt() < LISTING_TTL_MILLIS) {
      return cached.files();
    }
    var listing = firstOfEachModel(Stream.concat(Stream.of(project), project.allRequiredProjects()));
    LISTINGS.put(project.id(), new Listing(System.currentTimeMillis(), listing));
    return listing;
  }

  public static Optional<DmnFile> find(Project project, String model) {
    return list(project).stream().filter(file -> file.model().equals(model)).findFirst();
  }

  /** Of every project of the application. */
  public static List<DmnFile> listOfApplication() {
    return firstOfEachModel(Application.current().projects().all());
  }

  /** The first project with a model wins. */
  private static List<DmnFile> firstOfEachModel(Stream<? extends Project> projects) {
    var files = new LinkedHashMap<String, DmnFile>();
    projects.flatMap(project -> filesOf(project).stream()).forEach(file -> files.putIfAbsent(file.model(), file));
    return List.copyOf(files.values());
  }

  public static void refresh() {
    LISTINGS.clear();
  }

  /** Without the required projects. */
  public static List<DmnFile> filesOf(Project project) {
    Path root = ProjectRoot.of(project.directory());
    if (root == null) {
      return List.of();
    }
    try (Stream<Path> paths = Files.walk(root, MAX_DEPTH)) {
      return paths
          .filter(path -> path.getFileName() != null && path.getFileName().toString().endsWith(DMN_EXTENSION))
          .filter(path -> !isIgnored(root.relativize(path)))
          .filter(Files::isRegularFile)
          .sorted()
          .map(path -> new DmnFile(modelName(path), path, project.name(), version(project), application(project)))
          .toList();
    } catch (IOException | RuntimeException ex) {
      Ivy.log().warn(Logs.UNLISTABLE.formatted(project.name()), ex);
      return List.of();
    }
  }

  public static LoadedDmn load(DmnFile file) {
    try {
      return CONTENTS.get(file.path(), path -> parsed(file, Files.readString(path, StandardCharsets.UTF_8)));
    } catch (IOException ex) {
      throw new IllegalStateException(Errors.UNREADABLE.formatted(file.path()), ex);
    }
  }

  private static LoadedDmn parsed(DmnFile file, String content) {
    try {
      return new LoadedDmn(file, content, DmnHash.of(content), DmnModelInfo.parse(content), null);
    } catch (IllegalArgumentException ex) {
      return new LoadedDmn(file, content, DmnHash.of(content), null, ex.getMessage());
    }
  }

  public static String modelName(Path path) {
    String fileName = path.getFileName().toString();
    return fileName.substring(0, fileName.length() - DMN_EXTENSION.length());
  }

  private static boolean isIgnored(Path relativePath) {
    for (Path segment : relativePath) {
      String folder = segment.toString();
      if (IGNORED_FOLDERS.contains(folder) || folder.startsWith(".")) {
        return true;
      }
    }
    return false;
  }

  private static String version(Project project) {
    try {
      return project.mavenCoordinates().version();
    } catch (RuntimeException ex) {
      return null;
    }
  }

  private static String application(Project project) {
    try {
      var application = project.app();
      return application.name() + " v" + application.version();
    } catch (RuntimeException ex) {
      return project.name();
    }
  }
}
