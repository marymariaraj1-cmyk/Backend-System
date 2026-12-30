package com.billing.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Ready-to-render print header for one group.
 *
 * <p>Everything that would otherwise be rebuilt for every print is pre-computed
 * by {@link com.billing.service.PrintHeaderProvider}: the mobile-number list,
 * the shop-logo SVG data URI and the religion-logo path/data URI. The frontend
 * only concatenates the non-empty values, it never touches the database.</p>
 *
 * <p>{@code configured = false} is a safe empty header. It is returned (and
 * cached) when the group has no row in BLOOMBUDDY_PRINT_CUSTOMIZATION yet, so
 * the UI can fall back to the old shop-profile header without an error.</p>
 */
public class PrintHeaderDTO {

    private boolean configured;

    private String religionLogo;
    private String religionSymbol;
    private String religionSentence;
    private String religionLogoPath;
    private String religionLogoDataUri;

    private String shopLogoText;
    private String shopLogoEmblem;
    private String shopLogoPalette;
    private String shopLogoLayout;
    /** 1-4 emblem position (1=front, 2=back, 3=both, 4=none). Horizontal only. */
    private String shopLogoEmblemPosition;
    private String shopLogoColor;
    private String shopLogoDataUri;

    private String shopName;
    private String shopAddress;
    private String shopDistrict;
    private String shopState;

    /** Thermal paper width for every print of this group: {@code 3in} or {@code 4in}. */
    private String paperSize;

    private List<String> mobileNumbers = new ArrayList<>();

    public static PrintHeaderDTO empty() {
        return new PrintHeaderDTO();
    }

    public boolean isConfigured() {
        return configured;
    }

    public void setConfigured(boolean configured) {
        this.configured = configured;
    }

    public String getReligionLogo() {
        return religionLogo;
    }

    public void setReligionLogo(String religionLogo) {
        this.religionLogo = religionLogo;
    }

    public String getReligionSymbol() {
        return religionSymbol;
    }

    public void setReligionSymbol(String religionSymbol) {
        this.religionSymbol = religionSymbol;
    }

    public String getReligionSentence() {
        return religionSentence;
    }

    public void setReligionSentence(String religionSentence) {
        this.religionSentence = religionSentence;
    }

    public String getReligionLogoPath() {
        return religionLogoPath;
    }

    public void setReligionLogoPath(String religionLogoPath) {
        this.religionLogoPath = religionLogoPath;
    }

    public String getReligionLogoDataUri() {
        return religionLogoDataUri;
    }

    public void setReligionLogoDataUri(String religionLogoDataUri) {
        this.religionLogoDataUri = religionLogoDataUri;
    }

    public String getShopLogoText() {
        return shopLogoText;
    }

    public void setShopLogoText(String shopLogoText) {
        this.shopLogoText = shopLogoText;
    }

    public String getShopLogoEmblem() {
        return shopLogoEmblem;
    }

    public void setShopLogoEmblem(String shopLogoEmblem) {
        this.shopLogoEmblem = shopLogoEmblem;
    }

    public String getShopLogoPalette() {
        return shopLogoPalette;
    }

    public void setShopLogoPalette(String shopLogoPalette) {
        this.shopLogoPalette = shopLogoPalette;
    }

    public String getShopLogoLayout() {
        return shopLogoLayout;
    }

    public void setShopLogoLayout(String shopLogoLayout) {
        this.shopLogoLayout = shopLogoLayout;
    }

    public String getShopLogoEmblemPosition() {
        return shopLogoEmblemPosition;
    }

    public void setShopLogoEmblemPosition(String shopLogoEmblemPosition) {
        this.shopLogoEmblemPosition = shopLogoEmblemPosition;
    }

    public String getShopLogoColor() {
        return shopLogoColor;
    }

    public void setShopLogoColor(String shopLogoColor) {
        this.shopLogoColor = shopLogoColor;
    }

    public String getShopLogoDataUri() {
        return shopLogoDataUri;
    }

    public void setShopLogoDataUri(String shopLogoDataUri) {
        this.shopLogoDataUri = shopLogoDataUri;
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

    public String getPaperSize() {
        return paperSize;
    }

    public void setPaperSize(String paperSize) {
        this.paperSize = paperSize;
    }

    public List<String> getMobileNumbers() {
        return mobileNumbers;
    }

    public void setMobileNumbers(List<String> mobileNumbers) {
        this.mobileNumbers = mobileNumbers != null ? mobileNumbers : new ArrayList<>();
    }
}
