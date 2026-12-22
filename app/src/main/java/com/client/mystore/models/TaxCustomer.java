package com.client.mystore.models;

/**
 * Saved B2B / Tax Invoice Customer record.
 */
public class TaxCustomer {

    public static final String DOMAIN_TAX_INVOICE = "TAX_INVOICE";
    public static final String DOMAIN_PAYMENT_RECEIPT = "PAYMENT_RECEIPT";

    private long id;
    private String name;
    private String ice;
    private String ifNumber;
    private String code;
    private String address;
    private String phone;
    private String email;
    private String customerDomain = DOMAIN_TAX_INVOICE;
    private long createdAtMillis;

    public TaxCustomer() {
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getName() {
        return name != null ? name : "";
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIce() {
        return ice != null ? ice : "";
    }

    public void setIce(String ice) {
        this.ice = ice;
    }

    public String getIfNumber() {
        return ifNumber != null ? ifNumber : "";
    }

    public void setIfNumber(String ifNumber) {
        this.ifNumber = ifNumber;
    }

    public String getCode() {
        return code != null ? code : "";
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getAddress() {
        return address != null ? address : "";
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhone() {
        return phone != null ? phone : "";
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email != null ? email : "";
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getCustomerDomain() {
        return customerDomain != null && !customerDomain.trim().isEmpty()
                ? customerDomain
                : DOMAIN_TAX_INVOICE;
    }

    public void setCustomerDomain(String customerDomain) {
        this.customerDomain = (customerDomain != null && !customerDomain.trim().isEmpty())
                ? customerDomain.trim()
                : DOMAIN_TAX_INVOICE;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public void setCreatedAtMillis(long createdAtMillis) {
        this.createdAtMillis = createdAtMillis;
    }
}
