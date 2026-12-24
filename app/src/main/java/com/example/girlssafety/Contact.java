package com.example.girlssafety;

/** A trusted person who receives emergency alerts. The list order is the order shown to the user. */
public class Contact {
    private String id = "";
    private String name = "";
    private String phoneNumber = "";
    private String relationship = "";
    private long createdAt;
    private long updatedAt;

    public Contact(String phoneNumber) {
        this("", phoneNumber);
    }

    public Contact(String name, String phoneNumber) {
        this.name = name == null ? "" : name.trim();
        this.phoneNumber = phoneNumber == null ? "" : phoneNumber.trim();
    }

    public Contact(String id, String name, String phoneNumber, String relationship, long createdAt, long updatedAt) {
        this(name, phoneNumber);
        this.id = id == null ? "" : id;
        this.relationship = relationship == null ? "" : relationship;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public Contact withId(String newId) {
        return new Contact(newId, name, phoneNumber, relationship, createdAt, updatedAt);
    }

    /** Stays the same when the name or number is edited. Contacts saved before IDs existed get one from their number. */
    public String getId() {
        if (!id.isEmpty()) return id;
        String digits = phoneNumber.replaceAll("\\D", "");
        return "n" + digits.substring(Math.max(0, digits.length() - 10));
    }

    public String getName() {
        return name;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    /** A {@link Relationship} key, or an empty string. */
    public String getRelationship() {
        return relationship;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    /** Name when there is one, otherwise the number. */
    public String getLabel() {
        return name.isEmpty() ? phoneNumber : name;
    }

    /** True when the user would see no difference. */
    public boolean sameDetails(Contact other) {
        return other != null && name.equals(other.name) && phoneNumber.equals(other.phoneNumber)
                && relationship.equals(other.relationship);
    }
}
