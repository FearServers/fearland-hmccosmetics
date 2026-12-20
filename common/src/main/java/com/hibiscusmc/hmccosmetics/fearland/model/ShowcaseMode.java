package com.hibiscusmc.hmccosmetics.fearland.model;

/** How the Vitrine selection is chosen: by the schedule (AUTO) or by an admin list that stays until {@code automatico}. */
public enum ShowcaseMode {
    AUTO,
    MANUAL;

    public static ShowcaseMode parse(String value) {
        return "manual".equalsIgnoreCase(value) ? MANUAL : AUTO;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
