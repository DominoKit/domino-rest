/*
 * Copyright © 2019 Dominokit
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.dominokit.rest.processor;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ResourceListProcessingStepTest {

  @TempDir Path tempDir;

  @Test
  void continuesGeneratingFactoriesAfterOneServiceFails() throws IOException {
    Path sourceRoot = Files.createDirectories(tempDir.resolve("src/example"));
    Path generatedSources = Files.createDirectories(tempDir.resolve("generated"));
    Path classes = Files.createDirectories(tempDir.resolve("classes"));

    List<String> serviceNames = new ArrayList<>();
    List<Path> sourceFiles = new ArrayList<>();
    serviceNames.add("BeforeService");
    sourceFiles.add(writeService(sourceRoot, "BeforeService", "String"));
    serviceNames.add("BrokenService");
    sourceFiles.add(writeService(sourceRoot, "BrokenService", "<T> T"));
    for (int index = 0; index < 8; index++) {
      String serviceName = "AfterService" + index;
      serviceNames.add(serviceName);
      sourceFiles.add(writeService(sourceRoot, serviceName, "String"));
    }
    Path packageInfo =
        Files.writeString(
            sourceRoot.resolve("package-info.java"),
            "@org.dominokit.rest.shared.request.service.annotations.ResourceList({"
                + serviceNames.stream()
                    .map(serviceName -> "example." + serviceName + ".class")
                    .collect(java.util.stream.Collectors.joining(", "))
                + "})\n"
                + "package example;\n",
            StandardCharsets.UTF_8);
    sourceFiles.add(packageInfo);

    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    try (StandardJavaFileManager fileManager =
        compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
      Iterable<? extends JavaFileObject> compilationUnits =
          fileManager.getJavaFileObjectsFromPaths(sourceFiles);
      List<String> options =
          Arrays.asList(
              "-classpath",
              System.getProperty("java.class.path"),
              "-processorpath",
              System.getProperty("java.class.path"),
              "-processor",
              RequestFactoryProcessor.class.getName(),
              "-s",
              generatedSources.toString(),
              "-d",
              classes.toString());

      boolean compiled =
          compiler.getTask(null, fileManager, diagnostics, options, null, compilationUnits).call();

      assertThat(compiled).isFalse();
      assertThat(generatedSources.resolve("example/BeforeServiceFactory.java"))
          .withFailMessage("Compiler diagnostics: %s", diagnostics.getDiagnostics())
          .exists();
      assertThat(generatedSources.resolve("example/BrokenServiceFactory.java")).doesNotExist();
      for (int index = 0; index < 8; index++) {
        assertThat(generatedSources.resolve("example/AfterService" + index + "Factory.java"))
            .withFailMessage("Compiler diagnostics: %s", diagnostics.getDiagnostics())
            .exists();
      }
      assertThat(diagnostics.getDiagnostics())
          .anySatisfy(
              diagnostic -> {
                assertThat(diagnostic.getKind()).isEqualTo(Diagnostic.Kind.ERROR);
                assertThat(diagnostic.getMessage(null))
                    .contains("error while creating source file", "IllegalArgumentException");
              });
    }
  }

  @Test
  void reportsUnresolvedResourceTypesAndContinuesGeneratingFactories() throws IOException {
    Path sourceRoot = Files.createDirectories(tempDir.resolve("unresolved-src/example"));
    Path generatedSources = Files.createDirectories(tempDir.resolve("unresolved-generated"));
    Path classes = Files.createDirectories(tempDir.resolve("unresolved-classes"));

    Path beforeService = writeService(sourceRoot, "BeforeUnresolvedService", "String");
    Path afterService = writeService(sourceRoot, "AfterUnresolvedService", "String");
    Path packageInfo =
        Files.writeString(
            sourceRoot.resolve("package-info.java"),
            "@org.dominokit.rest.shared.request.service.annotations.ResourceList({"
                + "example.BeforeUnresolvedService.class, example.MissingService.class, "
                + "example.AfterUnresolvedService.class})\n"
                + "package example;\n",
            StandardCharsets.UTF_8);
    List<Path> sourceFiles = Arrays.asList(beforeService, afterService, packageInfo);

    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    try (StandardJavaFileManager fileManager =
        compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
      Iterable<? extends JavaFileObject> compilationUnits =
          fileManager.getJavaFileObjectsFromPaths(sourceFiles);
      List<String> options =
          Arrays.asList(
              "-classpath",
              System.getProperty("java.class.path"),
              "-processorpath",
              System.getProperty("java.class.path"),
              "-processor",
              RequestFactoryProcessor.class.getName(),
              "-s",
              generatedSources.toString(),
              "-d",
              classes.toString());

      boolean compiled =
          compiler.getTask(null, fileManager, diagnostics, options, null, compilationUnits).call();

      assertThat(compiled).isFalse();
      assertThat(generatedSources.resolve("example/BeforeUnresolvedServiceFactory.java"))
          .withFailMessage("Compiler diagnostics: %s", diagnostics.getDiagnostics())
          .exists();
      assertThat(generatedSources.resolve("example/AfterUnresolvedServiceFactory.java"))
          .withFailMessage("Compiler diagnostics: %s", diagnostics.getDiagnostics())
          .exists();
      assertThat(diagnostics.getDiagnostics())
          .anySatisfy(
              diagnostic -> {
                assertThat(diagnostic.getKind()).isEqualTo(Diagnostic.Kind.ERROR);
                assertThat(diagnostic.getMessage(null))
                    .contains("Cannot generate factory for an unresolved type in @ResourceList");
              });
    }
  }

  private Path writeService(Path sourceRoot, String serviceName, String returnType)
      throws IOException {
    String declaration =
        "package example;\n"
            + "@jakarta.ws.rs.Path(\"/"
            + serviceName.toLowerCase()
            + "\")\n"
            + "public interface "
            + serviceName
            + " {\n"
            + "  @jakarta.ws.rs.GET "
            + returnType
            + " get();\n"
            + "}\n";
    return Files.writeString(
        sourceRoot.resolve(serviceName + ".java"), declaration, StandardCharsets.UTF_8);
  }
}
