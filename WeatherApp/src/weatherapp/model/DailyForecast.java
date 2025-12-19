package weatherapp.model;

import java.time.LocalDate;

public class DailyForecast {
    private LocalDate date;
    private double minTemp;
    private double maxTemp;
    private String description;
    private String iconCode;

    public DailyForecast(LocalDate date, double minTemp, double maxTemp,
                         String description, String iconCode) {
        this.date = date;
        this.minTemp = minTemp;
        this.maxTemp = maxTemp;
        this.description = description;
        this.iconCode = iconCode;
    }

    public LocalDate getDate() {
        return date;
    }

    public double getMinTemp() {
        return minTemp;
    }

    public double getMaxTemp() {
        return maxTemp;
    }

    public String getDescription() {
        return description;
    }

    public String getIconCode() {
        return iconCode;
    }
}