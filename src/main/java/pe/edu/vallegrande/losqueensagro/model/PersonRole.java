package pe.edu.vallegrande.losqueensagro.model;

public enum PersonRole {
    ADMINISTRATOR("ADM"),
    SELLER("VEN"),
    WAREHOUSE("ALM"),
    CUSTOMER("CLI");

    private final String code;

    PersonRole(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static PersonRole fromCode(String code) {
        if (code == null) {
            throw new IllegalArgumentException("Person role is required");
        }
        for (PersonRole role : values()) {
            if (role.code.equalsIgnoreCase(code.trim())) {
                return role;
            }
        }
        throw new IllegalArgumentException("Unknown person role: " + code);
    }
}
