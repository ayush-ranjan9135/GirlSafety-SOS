package com.example.girlssafety;

/** A trusted person who receives emergency alerts. The list order is the order shown to the user. */
public class Contact {
    private String name = "";
    private String phoneNumber = "";

    public Contact() {
    }

    public Contact(String phoneNumber) {
        this("", phoneNumber);
    }

    public Contact(String name, String phoneNumber) {
        setName(name);
        setPhoneNumber(phoneNumber);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? "" : name.trim();
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber == null ? "" : phoneNumber.trim();
    }

    /** Name when there is one, otherwise the number. */
    public String getLabel() {
        return name.isEmpty() ? phoneNumber : name;
    }
}
