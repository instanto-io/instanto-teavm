/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import org.teavm.model.AccessLevel;
import org.teavm.model.ClassHolder;
import org.teavm.model.ClassHolderTransformer;
import org.teavm.model.ClassHolderTransformerContext;
import org.teavm.model.ElementModifier;
import org.teavm.model.MethodDescriptor;
import org.teavm.model.MethodHolder;
import org.teavm.model.ValueType;
import org.teavm.model.emit.ProgramEmitter;
import org.teavm.model.emit.ValueEmitter;

/**
 * Adds the missing class-library methods, and replaces the bodies of faulty ones, by delegating to
 * plain Java helpers.
 */
final class ClasslibAdditions implements ClassHolderTransformer {
  private static final ValueType STREAM = ValueType.object("java.util.stream.Stream");
  private static final ValueType CHARS = ValueType.arrayOf(ValueType.CHARACTER);
  private static final ValueType INT = ValueType.INTEGER;
  private static final ValueType CHAR_SEQUENCE = ValueType.object("java.lang.CharSequence");
  private static final ValueType OBJECT = ValueType.object("java.lang.Object");
  private static final ValueType CONCURRENT_HASH_MAP =
      ValueType.object("java.util.concurrent.ConcurrentHashMap");
  private static final ValueType FUNCTION = ValueType.object("java.util.function.Function");
  private static final ValueType UUID = ValueType.object("java.util.UUID");
  private static final ValueType APPENDABLE = ValueType.object("java.lang.Appendable");
  private static final ValueType OBJECTS = ValueType.arrayOf(OBJECT);
  private static final ValueType LOCALE = ValueType.object("java.util.Locale");
  private static final String TEAVM_FORMAT_VALUE = "formatValueOfTeaVm";
  private static final ValueType BI_FUNCTION = ValueType.object("java.util.function.BiFunction");

  @Override
  public void transformClass(ClassHolder cls, ClassHolderTransformerContext context) {
    switch (cls.getName()) {
      case "java.lang.String" -> addStringLines(cls, context);
      case "java.util.Collection" -> addParallelStream(cls, context);
      case "java.lang.Character" -> {
        addDirectionality(cls, context, ValueType.CHARACTER);
        addDirectionality(cls, context, ValueType.INTEGER);
        delegate(cls, context, "codePointCount", "count", CHARS, INT, INT, INT);
        delegate(cls, context, "offsetByCodePoints", "offset", CHAR_SEQUENCE, INT, INT, INT);
        delegate(cls, context, "offsetByCodePoints", "offset", CHARS, INT, INT, INT, INT, INT);
      }
      case "java.util.UUID" -> delegateRandomUuid(cls, context);
      case "java.util.Formatter$FormatWriter" -> addScientificFormats(cls, context);
      case "java.util.concurrent.ConcurrentHashMap" -> {
        delegateInstance(cls, context, "computeIfAbsent", OBJECT, FUNCTION, OBJECT);
        delegateInstance(cls, context, "computeIfPresent", OBJECT, BI_FUNCTION, OBJECT);
        addNewKeySet(cls, context);
      }
      default -> {
        // No additions needed for other classes
      }
    }
  }

  /** Adds the Java 8 static {@code newKeySet()} factories. */
  private static void addNewKeySet(ClassHolder cls, ClassHolderTransformerContext context) {
    ValueType keySetView = ValueType.object("java.util.concurrent.ConcurrentHashMap$KeySetView");
    addNewKeySet(cls, context, new MethodDescriptor("newKeySet", keySetView), keySetView, false);
    addNewKeySet(
        cls, context, new MethodDescriptor("newKeySet", INT, keySetView), keySetView, true);
  }

  private static void addNewKeySet(
      ClassHolder cls,
      ClassHolderTransformerContext context,
      MethodDescriptor descriptor,
      ValueType keySetView,
      boolean withCapacity) {
    if (cls.getMethod(descriptor) != null) return;
    MethodHolder method = new MethodHolder(descriptor);
    method.setLevel(AccessLevel.PUBLIC);
    method.getModifiers().add(ElementModifier.STATIC);
    ProgramEmitter emit = ProgramEmitter.create(method, context.getHierarchy());
    ValueEmitter map =
        withCapacity
            ? emit.construct(
                "java.util.concurrent.ConcurrentHashMap", emit.var(1, ValueType.INTEGER))
            : emit.construct("java.util.concurrent.ConcurrentHashMap");
    emit.construct("java.util.concurrent.ConcurrentHashMap$KeySetView", map).returnValue();
    cls.addMethod(method);
  }

  /**
   * Replaces the body of the instance method {@code name(parameters...)}, whose last type is the
   * result, with a call to {@code ConcurrentMaps.name} taking the map and the same arguments.
   * Absent methods are left alone.
   */
  private static void delegateInstance(
      ClassHolder cls, ClassHolderTransformerContext context, String name, ValueType... signature) {
    MethodHolder method = cls.getMethod(new MethodDescriptor(name, signature));
    if (method == null || method.hasModifier(ElementModifier.STATIC)) return;
    ValueType result = signature[signature.length - 1];
    ProgramEmitter emit = ProgramEmitter.create(method, context.getHierarchy());
    ValueEmitter[] arguments = new ValueEmitter[signature.length];
    arguments[0] = emit.var(0, CONCURRENT_HASH_MAP);
    for (int index = 0; index < signature.length - 1; index++) {
      arguments[index + 1] = emit.var(index + 1, signature[index]);
    }
    emit.invoke(ConcurrentMaps.class.getName(), name, result, arguments).returnValue();
  }

  /**
   * Gives TeaVM's formatter the {@code e}, {@code E}, {@code g} and {@code G} conversions. Its
   * {@code formatValue(char)}, which handles one conversion for the specifier just read, is kept
   * under another name, and the new body offers each conversion to {@link ScientificFormats} first,
   * passing the writer's output, arguments, flags, width, precision and locale, and calls the kept
   * method for any other conversion.
   */
  private static void addScientificFormats(ClassHolder cls, ClassHolderTransformerContext context) {
    MethodDescriptor formatValue =
        new MethodDescriptor("formatValue", ValueType.CHARACTER, ValueType.VOID);
    MethodHolder method = cls.getMethod(formatValue);
    if (method == null
        || cls.getMethod(
                new MethodDescriptor(TEAVM_FORMAT_VALUE, ValueType.CHARACTER, ValueType.VOID))
            != null) {
      return;
    }
    MethodHolder kept =
        new MethodHolder(
            new MethodDescriptor(TEAVM_FORMAT_VALUE, ValueType.CHARACTER, ValueType.VOID));
    kept.setLevel(AccessLevel.PRIVATE);
    kept.setProgram(method.getProgram());
    cls.addMethod(kept);

    ValueType writer = ValueType.object(cls.getName());
    ProgramEmitter emit = ProgramEmitter.create(method, context.getHierarchy());
    ValueEmitter self = emit.var(0, writer);
    ValueEmitter conversion = emit.var(1, ValueType.CHARACTER);
    ValueEmitter handled =
        emit.invoke(
            ScientificFormats.class.getName(),
            "write",
            ValueType.BOOLEAN,
            self.getField("out", APPENDABLE),
            self.getField("args", OBJECTS),
            self.getField("argumentIndex", INT),
            conversion,
            self.getField("flags", INT),
            self.getField("width", INT),
            self.getField("precision", INT),
            self.getField("locale", LOCALE));
    emit.when(handled.isFalse())
        .thenDo(() -> self.invokeSpecial(TEAVM_FORMAT_VALUE, ValueType.VOID, conversion));
    emit.exit();
  }

  /** Replaces the body of {@code static UUID randomUUID()} with {@code RandomUuids.random()}. */
  private static void delegateRandomUuid(ClassHolder cls, ClassHolderTransformerContext context) {
    MethodHolder method = cls.getMethod(new MethodDescriptor("randomUUID", UUID));
    if (method == null || !method.hasModifier(ElementModifier.STATIC)) return;
    ProgramEmitter emit = ProgramEmitter.create(method, context.getHierarchy());
    emit.invoke(RandomUuids.class.getName(), "random", UUID).returnValue();
  }

  /** {@code public Stream<String> lines()}, calling {@code StringAdditions.lines(this)}. */
  private static void addStringLines(ClassHolder cls, ClassHolderTransformerContext context) {
    MethodDescriptor lines = new MethodDescriptor("lines", STREAM);
    if (cls.getMethod(lines) != null) return;
    MethodHolder method = new MethodHolder(lines);
    method.setLevel(AccessLevel.PUBLIC);
    ProgramEmitter emit = ProgramEmitter.create(method, context.getHierarchy());
    emit.invoke(
            StringAdditions.class.getName(),
            "lines",
            STREAM,
            emit.var(0, ValueType.object("java.lang.String")))
        .returnValue();
    cls.addMethod(method);
  }

  /**
   * {@code default Stream<E> parallelStream()}, calling {@code
   * CollectionAdditions.parallelStream(this)}. Subtypes inherit it, so {@code List} and {@code Set}
   * get it too.
   */
  private static void addParallelStream(ClassHolder cls, ClassHolderTransformerContext context) {
    MethodDescriptor parallelStream = new MethodDescriptor("parallelStream", STREAM);
    if (cls.getMethod(parallelStream) != null) return;
    MethodHolder method = new MethodHolder(parallelStream);
    method.setLevel(AccessLevel.PUBLIC);
    ProgramEmitter emit = ProgramEmitter.create(method, context.getHierarchy());
    emit.invoke(
            CollectionAdditions.class.getName(),
            "parallelStream",
            STREAM,
            emit.var(0, ValueType.object("java.util.Collection")))
        .returnValue();
    cls.addMethod(method);
  }

  /** {@code public static byte getDirectionality(char|int)}, calling {@code Directionality.of}. */
  private static void addDirectionality(
      ClassHolder cls, ClassHolderTransformerContext context, ValueType parameter) {
    MethodDescriptor descriptor =
        new MethodDescriptor("getDirectionality", parameter, ValueType.BYTE);
    if (cls.getMethod(descriptor) != null) return;
    MethodHolder method = new MethodHolder(descriptor);
    method.setLevel(AccessLevel.PUBLIC);
    method.getModifiers().add(ElementModifier.STATIC);
    ProgramEmitter emit = ProgramEmitter.create(method, context.getHierarchy());
    emit.invoke(Directionality.class.getName(), "of", ValueType.BYTE, emit.var(1, parameter))
        .returnValue();
    cls.addMethod(method);
  }

  /**
   * Replaces the body of the static {@code name(parameters...)}, whose last type is the result,
   * with a call to {@code CodePoints.helper} taking the same arguments. Absent methods are left
   * alone.
   */
  private static void delegate(
      ClassHolder cls,
      ClassHolderTransformerContext context,
      String name,
      String helper,
      ValueType... signature) {
    MethodHolder method = cls.getMethod(new MethodDescriptor(name, signature));
    if (method == null || !method.hasModifier(ElementModifier.STATIC)) return;
    ValueType result = signature[signature.length - 1];
    ProgramEmitter emit = ProgramEmitter.create(method, context.getHierarchy());
    ValueEmitter[] arguments = new ValueEmitter[signature.length - 1];
    for (int index = 0; index < arguments.length; index++) {
      arguments[index] = emit.var(index + 1, signature[index]);
    }
    emit.invoke(CodePoints.class.getName(), helper, result, arguments).returnValue();
  }
}
