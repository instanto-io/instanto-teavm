/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TargetPlatformIndexTest {
  @Rule public final TemporaryFolder folder = new TemporaryFolder();

  private final TargetPlatformIndex index =
      TargetPlatformIndex.load(TargetPlatformIndexTest.class.getClassLoader());

  @Test
  public void marksPackagesAndClassesFromTheIndex() {
    assertTrue(index.isJvm("io.instanto.teavm.onejar.fixture.jvm.JvmGreeter"));
    assertTrue(index.isJvm("third.party.jvm.Provider"));
    assertFalse(index.isJvm("io.instanto.teavm.onejar.fixture.teavm.BrowserGreeter"));
    assertFalse(index.isJvm("io.instanto.teavm.onejar.fixture.Greeter"));
  }

  @Test
  public void nestedClassesFollowTheirOuterClassEntry() {
    assertFalse(index.isJvm("io.instanto.teavm.onejar.fixture.Portable"));
    assertTrue(index.isJvm("io.instanto.teavm.onejar.fixture.Portable$JvmInner"));
    assertTrue(index.isJvm("io.instanto.teavm.onejar.fixture.Portable$JvmInner$1"));
  }

  @Test
  public void packageEntriesAreExactNotPrefixes() {
    assertFalse(index.isJvm("io.instanto.teavm.onejar.fixture.jvm.internal.Helper"));
    assertFalse(index.isJvm("unindexed.jvm.Provider"));
  }

  @Test
  public void conflictingLibrariesFailNamingBothOrigins() throws IOException {
    Path first = library("example:first:1", "JVM");
    Path second = library("example:second:1", "TEAVM");
    try (URLClassLoader loader =
        new URLClassLoader(new URL[] {first.toUri().toURL(), second.toUri().toURL()}, null)) {
      IllegalStateException failure =
          assertThrows(IllegalStateException.class, () -> TargetPlatformIndex.load(loader));
      String message = failure.getCause().getMessage();
      assertTrue(message, message.contains("example:first:1"));
      assertTrue(message, message.contains("example:second:1"));
    }
  }

  @Test
  public void anUnknownFormatFails() throws IOException {
    Path root = folder.newFolder().toPath();
    write(root, "format=2\n");
    try (URLClassLoader loader = new URLClassLoader(new URL[] {root.toUri().toURL()}, null)) {
      assertThrows(IllegalStateException.class, () -> TargetPlatformIndex.load(loader));
    }
  }

  private Path library(String origin, String target) throws IOException {
    Path root = folder.newFolder().toPath();
    write(
        root,
        String.join(
            "\n",
            "format=1",
            "origin=" + encode(origin),
            "entries=1",
            "entry.0.kind=PACKAGE",
            "entry.0.name=" + encode("example.shared"),
            "entry.0.target=" + target,
            ""));
    return root;
  }

  private static void write(Path root, String content) throws IOException {
    Path file = root.resolve(TargetPlatformIndex.RESOURCE);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content, StandardCharsets.UTF_8);
  }

  private static String encode(String value) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(value.getBytes(StandardCharsets.UTF_8));
  }
}
