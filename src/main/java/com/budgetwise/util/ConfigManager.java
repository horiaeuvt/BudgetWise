package com.budgetwise.util;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

public class ConfigManager {
    private static ConfigManager instance;
    private Properties properties;

    private ConfigManager() {
        properties = new Properties();
        try {
            // Try loading a config file if it exists, otherwise defaults
            properties.load(new FileInputStream("config.properties"));
        } catch (IOException e) {
            // Default settings
            properties.setProperty("theme", "dark");
            properties.setProperty("version", "1.0");
        }
    }

    public static ConfigManager getInstance() {
        if (instance == null) {
            instance = new ConfigManager();
        }
        return instance;
    }

    public String getProperty(String key) {
        return properties.getProperty(key);
    }
}