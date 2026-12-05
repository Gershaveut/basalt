package org.gershaveut.basalt_share;

import jakarta.annotation.Nullable;
import net.harawata.appdirs.AppDirs;
import net.harawata.appdirs.AppDirsFactory;

import org.apache.commons.lang3.SystemUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.util.Pair;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

public final class Util {
	private static final Logger LOGGER = LoggerFactory.getLogger(Util.class);
	
	public static final String APPLICATION_NAME = "basalt";
	public static final String APPLICATION_FORMAT = ".basalt";
	
	public static final byte NETWORK_VERSION = 5;
	public static final String APPLICATION_VERSION = "0.6";

	public static final AppDirs appDirs = AppDirsFactory.getInstance();
	
    public static String savePrefix(String path) {
		return appDirs.getUserDataDir(APPLICATION_NAME, null, null) + "/" + path;
	}

	public static String cachePrefix(String path) {
		return appDirs.getUserCacheDir(APPLICATION_NAME, APPLICATION_VERSION, null) + "/" + path;
	}
	
	public static Pair<String, String> splitAbsolutePath(String absolutePath, String slash) {
		var lastSlashIndex = absolutePath.lastIndexOf(slash) + 1;

		var name = absolutePath.substring(lastSlashIndex);
		var path = absolutePath.substring(0, lastSlashIndex);

		return Pair.of(name, path);
	}

	public static ObjectMapper getMapper() {
		var mapper = new ObjectMapper();
		mapper.writer(SerializationFeature.INDENT_OUTPUT);

		return mapper;
	}
	
	public static boolean isNote(@Nullable String extension) {
		return Objects.equals(extension, "md");
	}
}
