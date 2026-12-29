package me.barbieloth.silentwars.momo.behavior;

public enum MomoMode {

    FOLLOW(0, "follow"),
    STAY(1, "stay"),
    SIT(2, "sit"),
    WANDER(3, "wander"),
    RETURN_HOME(4, "return_home");

    private final int id;
    private final String key;

    MomoMode(int id, String key) {

        this.id = id;
        this.key = key;
    }

    public int id() {
        return id;
    }

    public String translationKey() {

        return "mode.silentwars.momo." + key;
    }

    public String descriptionKey() {

        return translationKey() + ".description";
    }

    public static MomoMode fromId(int id) {

        for (MomoMode mode : values()) {

            if (mode.id == id) {
                return mode;
            }
        }

        return WANDER;
    }
}