package weatherapp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import weatherapp.exception.CityNotFoundException;
import weatherapp.exception.WeatherApiException;
import weatherapp.model.City;
import weatherapp.model.WeatherData;

import java.util.List;

public class WeatherService {

    private static final Logger logger = LoggerFactory.getLogger(WeatherService.class);

    private final WeatherApiClient apiClient;
    private final CityStorage cityStorage;

    public WeatherService() {
        this.apiClient = new WeatherApiClient();
        this.cityStorage = new CityStorage();
    }

    public List<City> searchCities(String query) throws WeatherApiException {
        logger.info("Пользователь ищет город: {}", query);
        return apiClient.searchCities(query);
    }

    public WeatherData loadWeather(City city) throws WeatherApiException, CityNotFoundException {
        logger.info("Загрузка погоды для города: {}", city.getDisplayName());
        WeatherData data = apiClient.getWeatherForCity(city);
        cityStorage.saveCity(city);
        logger.info("Город сохранён как последний выбранный");
        return data;
    }

    public City loadLastCity() {
        City city = cityStorage.loadCity();
        if (city != null) {
            logger.info("Загружен последний выбранный город: {}", city.getDisplayName());
        } else {
            logger.info("Последний выбранный город не найден");
        }
        return city;
    }
}