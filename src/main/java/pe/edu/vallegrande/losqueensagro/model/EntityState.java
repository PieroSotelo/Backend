package pe.edu.vallegrande.losqueensagro.model;

public enum EntityState {
    ACTIVE("A"),
    INACTIVE("I"),
    ALL("T");

    private final String code;

    EntityState(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static EntityState fromCode(String code) {
        if (code == null) {
            return ALL;
        }
        for (EntityState state : values()) {
            if (state.code.equalsIgnoreCase(code.trim())) {
                return state;
            }
        }
        throw new IllegalArgumentException("Unknown entity state: " + code);
    }
}
