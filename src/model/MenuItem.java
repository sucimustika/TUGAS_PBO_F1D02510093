package model;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Represents a beverage or pastry item available in the cafe menu.
 */
public class MenuItem {
    private static final Locale ID_LOCALE = Locale.forLanguageTag("id-ID");

    private final int id;
    private final String name;
    private final String category;
    private final int prepSeconds;
    private final BigDecimal price;
    private final boolean active;

    public MenuItem(int id, String name, String category, int prepSeconds, BigDecimal price, boolean active) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.prepSeconds = prepSeconds;
        this.price = price;
        this.active = active;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public int getPrepSeconds() {
        return prepSeconds;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public boolean isActive() {
        return active;
    }

    public String getFormattedPrice() {
        NumberFormat nf = NumberFormat.getNumberInstance(ID_LOCALE);
        nf.setMaximumFractionDigits(0);
        return "Rp " + nf.format(price);
    }

    @Override
    public String toString() {
        return String.format("%s - %s (%ds)", name, getFormattedPrice(), prepSeconds);
    }
}
