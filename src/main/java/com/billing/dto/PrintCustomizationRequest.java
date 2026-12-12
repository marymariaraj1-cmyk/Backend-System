package com.billing.dto;

/**
 * Editable print header fields submitted by the Print Customization screen.
 * Identity and audit columns are filled server-side from the session.
 */
public class PrintCustomizationRequest {

    private String religionLogo;
    private String religionSentence;
    private String shopLogoText;
    private String shopLogoColor;
    private String shopName;
    private String shopAddress;
    private String shopDistrict;
    private String shopState;
    private String mobileNumbers;
    /** Thermal paper width: {@code 3in} or {@code 4in}. */
    private String paperSize;

    public String getReligionLogo() {
        return religionLogo;
    }

    public void setReligionLogo(String religionLogo) {
        this.religionLogo = religionLogo;
    }

    public String getReligionSentence() {
        return religionSentence;
    }

    public void setReligionSentence(String religionSentence) {
        this.religionSentence = religionSentence;
    }

    public String getShopLogoText() {
        return shopLogoText;
    }

    public void setShopLogoText(String shopLogoText) {
        this.shopLogoText = shopLogoText;
    }

    public String getShopLogoColor() {
        return shopLogoColor;
    }

    public void setShopLogoColor(String shopLogoColor) {
        this.shopLogoColor = shopLogoColor;
    }

    public String getShopName() {
        return shopName;
    }

    public void setShopName(String shopName) {
        this.shopName = shopName;
    }

    public String getShopAddress() {
        return shopAddress;
    }

    public void setShopAddress(String shopAddress) {
        this.shopAddress = shopAddress;
    }

    public String getShopDistrict() {
        return shopDistrict;
    }

    public void setShopDistrict(String shopDistrict) {
        this.shopDistrict = shopDistrict;
    }

    public String getShopState() {
        return shopState;
    }

    public void setShopState(String shopState) {
        this.shopState = shopState;
    }

    public String getMobileNumbers() {
        return mobileNumbers;
    }

    public void setMobileNumbers(String mobileNumbers) {
        this.mobileNumbers = mobileNumbers;
    }

    public String getPaperSize() {
        return paperSize;
    }

    public void setPaperSize(String paperSize) {
        this.paperSize = paperSize;
    }
}
