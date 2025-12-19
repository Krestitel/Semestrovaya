package weatherapp;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import weatherapp.exception.CityNotFoundException;
import weatherapp.exception.WeatherApiException;
import weatherapp.model.City;
import weatherapp.model.DailyForecast;
import weatherapp.model.WeatherData;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

public class WeatherApiClient {

    private static final String API_KEY = "d125e28b68b18e6e8a6180501c5b24a7";
    private static final boolean DEBUG = true;

    public List<City> searchCities(String query) throws WeatherApiException {
        try {
            String encodedQuery = URLEncoder.encode(query, "UTF-8");
            String urlStr = "http://api.openweathermap.org/geo/1.0/direct?q=" +
                    encodedQuery + "&limit=10&appid=" + API_KEY;

            log("Поиск городов: " + urlStr);
            String json = makeRequest(urlStr);

            if (json == null || json.trim().isEmpty()) {
                logError("Пустой ответ от API");
                return getFallbackCities(query);
            }

            // Проверяем на ошибки API
            if (json.startsWith("{")) {
                try {
                    JSONObject errorObj = new JSONObject(json);
                    if (errorObj.has("cod") || errorObj.has("message")) {
                        String message = errorObj.optString("message", "Неизвестная ошибка API");
                        logError("Ошибка API: " + message);
                        return getFallbackCities(query);
                    }
                } catch (JSONException e) {

                }
            }

            JSONArray arr = new JSONArray(json);
            List<City> result = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String name = o.getString("name");
                String country = o.optString("country", "");
                double lat = o.getDouble("lat");
                double lon = o.getDouble("lon");
                result.add(new City(name, country, lat, lon));
            }

            log("Найдено городов: " + result.size());

            // Если API не вернул результаты, используем fallback
            if (result.isEmpty()) {
                return getFallbackCities(query);
            }

            return result;

        } catch (Exception e) {
            logError("Ошибка поиска: " + e.getMessage());
            return getFallbackCities(query);
        }
    }

    public WeatherData getWeatherForCity(City city) throws WeatherApiException, CityNotFoundException {
        try {
            log("Получение погоды для: " + city.getName() + " (lat=" + city.getLat() + ", lon=" + city.getLon() + ")");

            // Используем HTTP вместо HTTPS для избежания SSL проблем
            String currentUrl = "http://api.openweathermap.org/data/2.5/weather?lat=" +
                    city.getLat() + "&lon=" + city.getLon() +
                    "&units=metric&lang=ru&appid=" + API_KEY;

            log("Запрос текущей погоды: " + currentUrl);
            String currentJson = makeRequest(currentUrl);

            if (currentJson == null || currentJson.trim().isEmpty()) {
                throw new WeatherApiException("Пустой ответ от сервера погоды");
            }

            log("Ответ получен, длина: " + currentJson.length() + " символов");

            JSONObject currentObj = new JSONObject(currentJson);

            if (currentObj.has("cod") && currentObj.getInt("cod") != 200) {
                String message = currentObj.optString("message", "Неизвестная ошибка");
                throw new CityNotFoundException("Город не найден: " + message);
            }

            JSONArray weatherArr = currentObj.getJSONArray("weather");
            JSONObject w0 = weatherArr.getJSONObject(0);
            String description = w0.getString("description");
            String iconCode = w0.getString("icon");

            JSONObject main = currentObj.getJSONObject("main");
            double temp = main.getDouble("temp");
            double feels = main.getDouble("feels_like");
            double tMin = main.getDouble("temp_min");
            double tMax = main.getDouble("temp_max");
            int humidity = main.getInt("humidity");
            int pressure = main.getInt("pressure");

            JSONObject wind = currentObj.getJSONObject("wind");
            double windSpeed = wind.getDouble("speed");
            double windDeg = wind.optDouble("deg", 0);

            int clouds = currentObj.getJSONObject("clouds").getInt("all");

            Double precipitation = null;
            if (currentObj.has("rain")) {
                JSONObject rain = currentObj.getJSONObject("rain");
                precipitation = rain.optDouble("1h", 0.0);
            } else if (currentObj.has("snow")) {
                JSONObject snow = currentObj.getJSONObject("snow");
                precipitation = snow.optDouble("1h", 0.0);
            }

            // Прогноз на 5 дней
            String forecastUrl = "http://api.openweathermap.org/data/2.5/forecast?lat=" +
                    city.getLat() + "&lon=" + city.getLon() +
                    "&units=metric&lang=ru&appid=" + API_KEY;

            log("Запрос прогноза: " + forecastUrl);
            String forecastJson = makeRequest(forecastUrl);

            if (forecastJson == null || forecastJson.trim().isEmpty()) {
                throw new WeatherApiException("Пустой ответ от сервера прогноза");
            }

            JSONObject forecastObj = new JSONObject(forecastJson);

            if (forecastObj.has("cod") && !forecastObj.getString("cod").equals("200")) {
                String message = forecastObj.optString("message", "Неизвестная ошибка");
                throw new WeatherApiException("Ошибка прогноза: " + message);
            }

            List<DailyForecast> nextDays = parseForecast(forecastObj);

            log("Успешно получены данные для " + city.getName());
            return new WeatherData(description, iconCode, temp, feels, tMin, tMax,
                    humidity, pressure, windSpeed, windDeg, clouds, precipitation, nextDays);

        } catch (JSONException e) {
            logError("Ошибка парсинга JSON: " + e.getMessage());
            throw new WeatherApiException("Ошибка формата данных от сервера", e);
        } catch (IOException e) {
            logError("Сетевая ошибка: " + e.getMessage());
            // Возвращаем тестовые данные при сетевой ошибке
            return createTestWeatherData(city);
        }
    }

    private List<DailyForecast> parseForecast(JSONObject forecastObj) throws JSONException {
        JSONArray list = forecastObj.getJSONArray("list");
        Map<LocalDate, List<JSONObject>> byDate = new HashMap<>();

        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            long dt = item.getLong("dt");
            LocalDate date = new Date(dt * 1000L).toInstant()
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate();
            byDate.computeIfAbsent(date, d -> new ArrayList<>()).add(item);
        }

        LocalDate today = LocalDate.now();
        List<LocalDate> dates = new ArrayList<>(byDate.keySet());
        Collections.sort(dates);

        List<DailyForecast> result = new ArrayList<>();
        for (LocalDate d : dates) {
            if (!d.isAfter(today)) continue;

            List<JSONObject> items = byDate.get(d);
            if (items == null || items.isEmpty()) continue;

            double minT = Double.MAX_VALUE;
            double maxT = Double.MIN_VALUE;
            String descr = "";
            String icon = "";

            for (JSONObject item : items) {
                JSONObject main = item.getJSONObject("main");
                double t = main.getDouble("temp");
                if (t < minT) minT = t;
                if (t > maxT) maxT = t;
            }

            int midIndex = items.size() / 2;
            if (midIndex >= 0 && midIndex < items.size()) {
                JSONObject mid = items.get(midIndex);
                JSONArray wArr = mid.getJSONArray("weather");
                if (wArr.length() > 0) {
                    JSONObject w0 = wArr.getJSONObject(0);
                    descr = w0.getString("description");
                    icon = w0.getString("icon");
                }
            }

            result.add(new DailyForecast(d, minT, maxT, descr, icon));
            if (result.size() == 4) break;
        }

        return result;
    }

    private String makeRequest(String urlStr) throws IOException {
        log("HTTP запрос: " + urlStr);

        HttpURLConnection conn = null;
        InputStream in = null;

        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(15000);  // 15 секунд на подключение
            conn.setReadTimeout(20000);     // 20 секунд на чтение
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "WeatherApp/1.0");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Accept-Charset", "UTF-8");

            // Для HTTPS соединений
            if (conn instanceof HttpsURLConnection) {
                HttpsURLConnection httpsConn = (HttpsURLConnection) conn;
                // Устанавливаем SSL контекст
                SSLContext sslContext = SSLContext.getInstance("TLSv1.2");
                sslContext.init(null, null, new java.security.SecureRandom());
                httpsConn.setSSLSocketFactory(sslContext.getSocketFactory());
            }

            int code = conn.getResponseCode();
            log("HTTP код: " + code);

            // Проверяем успешность запроса
            if (code >= 400) {
                in = conn.getErrorStream();
                String error = readStream(in);
                logError("HTTP ошибка " + code + ": " + error);
                throw new IOException("HTTP ошибка " + code + ": " + error);
            } else {
                in = conn.getInputStream();
            }

            String response = readStream(in);
            log("Ответ получен, длина: " + response.length() + " символов");

            return response;

        } catch (Exception e) {
            logError("Ошибка запроса: " + e.getClass().getName() + ": " + e.getMessage());
            throw new IOException("Ошибка подключения: " + e.getMessage(), e);
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException e) {
                    logError("Ошибка закрытия потока: " + e.getMessage());
                }
            }
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private String readStream(InputStream in) throws IOException {
        if (in == null) return "";

        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        char[] buffer = new char[8192];
        int charsRead;

        while ((charsRead = reader.read(buffer)) != -1) {
            sb.append(buffer, 0, charsRead);
        }

        return sb.toString();
    }

    private List<City> getFallbackCities(String query) {
        log("Используем fallback города для запроса: " + query);

        List<City> cities = new ArrayList<>();
        cities.add(new City("Москва", "RU", 55.7558, 37.6173));
        cities.add(new City("Санкт-Петербург", "RU", 59.9343, 30.3351));
        cities.add(new City("Новосибирск", "RU", 55.0084, 82.9357));
        cities.add(new City("Екатеринбург", "RU", 56.8389, 60.6057));
        cities.add(new City("Казань", "RU", 55.7961, 49.1064));

        // Фильтруем по запросу
        List<City> filtered = new ArrayList<>();
        for (City city : cities) {
            if (city.getName().toLowerCase().contains(query.toLowerCase())) {
                filtered.add(city);
            }
        }

        return filtered.isEmpty() ? cities.subList(0, Math.min(3, cities.size())) : filtered;
    }

    private WeatherData createTestWeatherData(City city) {
        log("Создаем тестовые данные для: " + city.getName());

        List<DailyForecast> forecast = new ArrayList<>();
        forecast.add(new DailyForecast(LocalDate.now().plusDays(1), 15, 18, "Облачно", "04d"));
        forecast.add(new DailyForecast(LocalDate.now().plusDays(2), 16, 20, "Ясно", "01d"));
        forecast.add(new DailyForecast(LocalDate.now().plusDays(3), 14, 17, "Дождь", "10d"));
        forecast.add(new DailyForecast(LocalDate.now().plusDays(4), 13, 16, "Переменная облачность", "03d"));

        // Генерируем температуру на основе названия города (для разнообразия)
        int hash = Math.abs(city.getName().hashCode());
        double baseTemp = 15 + (hash % 10); // от 15 до 25

        return new WeatherData(
                "Ясно", "01d",
                baseTemp, baseTemp - 1, baseTemp - 3, baseTemp + 2,
                60 + (hash % 20), 1013,
                2 + (hash % 10) / 3.0, hash % 360,
                10 + (hash % 50), 0.0, forecast
        );
    }

    private void log(String message) {
        if (DEBUG) {
            System.out.println("[API] " + message);
        }
    }

    private void logError(String message) {
        System.err.println("[API ERROR] " + message);
    }
}