package de.hysky.skyblocker;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;
import org.spongepowered.asm.mixin.extensibility.IMixinErrorHandler;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

/**
 * Reports every Skyblocker mixin that fails to apply, rather than stopping at the first one like {@link MixinsTest}.
 *
 * <p>Each target class is loaded separately, and an error handler downgrades apply errors to warnings so that Mixin
 * skips only the broken mixin and keeps applying the others to the same class. Useful when porting to a new
 * Minecraft version. Opt-in: run with {@code ./gradlew test --tests '*MixinAuditTest' -Dskyblocker.mixinAudit=true}.
 */
@EnabledIfSystemProperty(named = "skyblocker.mixinAudit", matches = "true")
public class MixinAuditTest {
	/** Stored in the system properties because Mixin instantiates the handler in its own class loader. */
	private static final String ERRORS_KEY = "skyblocker.mixinAudit.errors";
	private static final String MIXIN_CONFIG = "skyblocker.mixins.json";

	@BeforeAll
	public static void setupEnvironment() {
		errors().clear();
		Mixins.registerErrorHandlerClass(RecordingErrorHandler.class.getName());
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	public void auditAllMixins() {
		Set<String> targets = readTargets(MIXIN_CONFIG);
		Assertions.assertFalse(targets.isEmpty(), "Found no mixin targets");

		Map<String, String> loadFailures = new TreeMap<>();
		List<String> missing = new ArrayList<>();
		ClassLoader loader = MixinAuditTest.class.getClassLoader();
		for (String target : targets) {
			try {
				Class.forName(target.replace('/', '.'), false, loader);
			} catch (ClassNotFoundException | NoClassDefFoundError e) {
				// Usually a compatibility target from a mod that is not on the test classpath, listed in the report to check by hand
				if (!e.toString().contains("Mixin")) missing.add(target);
				else loadFailures.put(target, rootCause(e));
			} catch (Throwable t) {
				loadFailures.put(target, rootCause(t));
			}
		}

		StringBuilder report = new StringBuilder();
		List<String> errors = errors();
		report.append("Audited ").append(targets.size()).append(" target classes: ")
				.append(errors.size()).append(" mixin errors, ").append(loadFailures.size()).append(" class load failures\n");
		errors.stream().sorted().forEach(error -> report.append("MIXIN ").append(error).append('\n'));
		loadFailures.forEach((target, cause) -> report.append("LOAD ").append(target).append(": ").append(cause).append('\n'));
		missing.forEach(target -> report.append("NOT FOUND (not audited) ").append(target).append('\n'));
		report.append("Mixins disabled by MixinPlugin in this environment are not audited.\n");
		System.out.println(report);

		Assertions.assertTrue(errors.isEmpty() && loadFailures.isEmpty(), report::toString);
	}

	/** Reads the targets from the {@code @Mixin} annotation of every mixin listed in the config. */
	private static Set<String> readTargets(String configName) {
		try {
			JsonObject json = JsonParser.parseString(readResource(configName)).getAsJsonObject();
			String mixinPackage = json.get("package").getAsString();
			Set<String> targets = new TreeSet<>();
			for (String key : List.of("mixins", "client", "server")) {
				if (!json.has(key)) continue;
				for (JsonElement mixin : json.getAsJsonArray(key)) {
					ClassNode node = new ClassNode();
					new ClassReader(readResourceBytes((mixinPackage + "." + mixin.getAsString()).replace('.', '/') + ".class")).accept(node, ClassReader.SKIP_CODE);
					for (AnnotationNode annotation : node.invisibleAnnotations == null ? List.<AnnotationNode>of() : node.invisibleAnnotations) {
						if (!annotation.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;") || annotation.values == null) continue;
						for (int i = 0; i < annotation.values.size(); i += 2) {
							Object value = annotation.values.get(i + 1);
							switch ((String) annotation.values.get(i)) {
								case "value" -> ((List<?>) value).forEach(type -> targets.add(((Type) type).getClassName()));
								case "targets" -> ((List<?>) value).forEach(name -> targets.add(((String) name).replace('/', '.')));
								default -> {}
							}
						}
					}
				}
			}
			return targets;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static String readResource(String name) throws IOException {
		return new String(readResourceBytes(name), StandardCharsets.UTF_8);
	}

	private static byte[] readResourceBytes(String name) throws IOException {
		try (InputStream stream = MixinAuditTest.class.getClassLoader().getResourceAsStream(name)) {
			if (stream == null) throw new IOException("Missing resource " + name);
			return stream.readAllBytes();
		}
	}

	@SuppressWarnings("unchecked")
	private static List<String> errors() {
		return (List<String>) System.getProperties().computeIfAbsent(ERRORS_KEY, _ -> new CopyOnWriteArrayList<String>());
	}

	private static String rootCause(Throwable t) {
		Throwable cause = t;
		while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
		return cause.getClass().getSimpleName() + ": " + cause.getMessage();
	}

	public static class RecordingErrorHandler implements IMixinErrorHandler {
		@Override
		public ErrorAction onPrepareError(IMixinConfig config, Throwable th, IMixinInfo mixin, ErrorAction action) {
			return record("prepare", mixin, th, action);
		}

		@Override
		public ErrorAction onApplyError(String targetClassName, Throwable th, IMixinInfo mixin, ErrorAction action) {
			return record("apply to " + targetClassName, mixin, th, action);
		}

		private static ErrorAction record(String phase, IMixinInfo mixin, Throwable th, ErrorAction action) {
			if (!mixin.getClassName().startsWith("de.hysky.skyblocker.")) return action;
			errors().add(mixin.getClassName() + " (" + phase + "): " + rootCause(th));
			return ErrorAction.WARN;
		}
	}
}
