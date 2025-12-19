package weatherapp.model;

import java.util.List;

public class WeatherData {
    private String description;
    private String iconCode;
    private double temp;
    private double feelsLike;
    private double tempMin;
    private double tempMax;
    private int humidity;
    private int pressure;
    private double windSpeed;
    private double windDeg;
    private int clouds;
    private Double precipitationMm; // может быть null
    private List<DailyForecast> nextDays;

    public WeatherData(String description, String iconCode, double temp, double feelsLike,
                       double tempMin, double tempMax, int humidity, int pressure,
                       double windSpeed, double windDeg, int clouds, Double precipitationMm,
                       List<DailyForecast> nextDays) {
        this.description = description;
        this.iconCode = iconCode;
        this.temp = temp;
        this.feelsLike = feelsLike;
        this.tempMin = tempMin;
        this.tempMax = tempMax;
        this.humidity = humidity;
        this.pressure = pressure;
        this.windSpeed = windSpeed;
        this.windDeg = windDeg;
        this.clouds = clouds;
        this.precipitationMm = precipitationMm;
        this.nextDays = nextDays;
    }

    public String getDescription() { return description; }
    public String getIconCode() { return iconCode; }
    public double getTemp() { return temp; }
    public double getFeelsLike() { return feelsLike; }
    public double getTempMin() { return tempMin; }
    public double getTempMax() { return tempMax; }
    public int getHumidity() { return humidity; }
    public int getPressure() { return pressure; }
    public double getWindSpeed() { return windSpeed; }
    public double getWindDeg() { return windDeg; }
    public int getClouds() { return clouds; }
    public Double getPrecipitationMm() { return precipitationMm; }
    public List<DailyForecast> getNextDays() { return nextDays; }
}
