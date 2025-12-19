package weatherapp;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import weatherapp.exception.CityNotFoundException;
import weatherapp.exception.WeatherApiException;
import weatherapp.model.City;
import weatherapp.model.DailyForecast;
import weatherapp.model.WeatherData;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.List;

public class WeatherApp extends Application {

    private static final Logger logger = LoggerFactory.getLogger(WeatherApp.class);

    private WeatherService weatherService;

    private TextField searchField;
    private ListView<City> suggestionsList;
    private Label currentCityLabel;
    private Label currentTempLabel;
    private Label currentDescLabel;
    private Label detailsLabel;
    private ImageView iconView;
    private VBox forecastBox;

    @Override
    public void start(Stage primaryStage) {
        weatherService = new WeatherService();

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));

        // Верхняя панель: поиск
        VBox topBox = new VBox(5);
        HBox searchBox = new HBox(5);

        searchField = new TextField();
        searchField.setPromptText("Введите город...");
        Button searchButton = new Button("Найти");

        searchBox.getChildren().addAll(searchField, searchButton);
        suggestionsList = new ListView<>();
        suggestionsList.setMaxHeight(120);

        topBox.getChildren().addAll(searchBox, suggestionsList);

        // Центр: текущая погода
        VBox centerBox = new VBox(10);
        centerBox.setAlignment(Pos.TOP_LEFT);

        currentCityLabel = new Label("Город не выбран");
        currentTempLabel = new Label();
        currentDescLabel = new Label();
        detailsLabel = new Label();
        iconView = new ImageView();
        iconView.setFitWidth(80);
        iconView.setFitHeight(80);

        HBox currentTop = new HBox(10);
        VBox textInfo = new VBox(5);
        textInfo.getChildren().addAll(currentCityLabel, currentTempLabel, currentDescLabel);
        currentTop.getChildren().addAll(iconView, textInfo);

        centerBox.getChildren().addAll(currentTop, detailsLabel);

        // Нижняя часть: прогноз на 4 дня
        Label forecastLabel = new Label("Прогноз на 4 дня:");
        forecastBox = new VBox(5);

        VBox bottomBox = new VBox(5);
        bottomBox.getChildren().addAll(forecastLabel, forecastBox);

        root.setTop(topBox);
        root.setCenter(centerBox);
        root.setBottom(bottomBox);

        // Обработчики
        searchButton.setOnAction(e -> onSearch());
        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal.length() >= 2) {
                loadSuggestions(newVal);
            } else {
                suggestionsList.getItems().clear();
            }
        });

        suggestionsList.setOnMouseClicked(e -> {
            City selected = suggestionsList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                loadWeatherForCity(selected);
            }
        });

        // Попытаться загрузить последний город
        City last = weatherService.loadLastCity();
        if (last != null) {
            loadWeatherForCity(last);
        }

        Scene scene = new Scene(root, 600, 500);
        primaryStage.setTitle("Погода");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    private void onSearch() {
        String query = searchField.getText().trim();
        if (query.isEmpty()) {
            return;
        }
        loadSuggestions(query);
    }

    private void loadSuggestions(String query) {
        new Thread(() -> {
            try {
                List<City> cities = weatherService.searchCities(query);
                Platform.runLater(() -> {
                    suggestionsList.getItems().setAll(cities);
                });
            } catch (WeatherApiException e) {
                logger.error("Ошибка при поиске города", e);
                showError("Ошибка поиска города", e.getMessage());
            }
        }).start();
    }

    private void loadWeatherForCity(City city) {
        new Thread(() -> {
            try {
                WeatherData data = weatherService.loadWeather(city);
                Platform.runLater(() -> showWeather(city, data));
            } catch (CityNotFoundException e) {
                logger.error("Город не найден", e);
                Platform.runLater(() ->
                        showError("Город не найден", "Проверьте правильность написания."));
            } catch (WeatherApiException e) {
                logger.error("Ошибка получения погоды", e);
                Platform.runLater(() ->
                        showError("Ошибка", e.getMessage()));
            }
        }).start();
    }

    private void showWeather(City city, WeatherData data) {
        currentCityLabel.setText(city.getDisplayName());
        currentTempLabel.setText(String.format("Температура: %.1f °C (ощущается как %.1f °C)",
                data.getTemp(), data.getFeelsLike()));
        currentDescLabel.setText("Погода: " + data.getDescription());

        StringBuilder details = new StringBuilder();
        details.append(String.format("Мин/Макс за день: %.1f / %.1f °C%n",
                data.getTempMin(), data.getTempMax()));
        details.append(String.format("Влажность: %d%%%n", data.getHumidity()));
        details.append(String.format("Давление: %d гПа%n", data.getPressure()));
        details.append(String.format("Ветер: %.1f м/с, направление %.0f°%n",
                data.getWindSpeed(), data.getWindDeg()));
        details.append(String.format("Облачность: %d%%%n", data.getClouds()));
        if (data.getPrecipitationMm() != null) {
            details.append(String.format("Осадки (последний час): %.1f мм%n", data.getPrecipitationMm()));
        } else {
            details.append("Осадки: нет данных\n");
        }

        detailsLabel.setText(details.toString());

        loadIcon(data.getIconCode(), iconView);

        forecastBox.getChildren().clear();
        for (DailyForecast f : data.getNextDays()) {
            HBox line = new HBox(10);
            Label dateLbl = new Label(f.getDate().toString());
            Label tempLbl = new Label(String.format("Мин/Макс: %.1f / %.1f °C",
                    f.getMinTemp(), f.getMaxTemp()));
            Label descLbl = new Label(f.getDescription());
            ImageView iv = new ImageView();
            iv.setFitWidth(40);
            iv.setFitHeight(40);
            loadIcon(f.getIconCode(), iv);

            line.getChildren().addAll(dateLbl, tempLbl, descLbl, iv);
            forecastBox.getChildren().add(line);
        }
    }

    private void loadIcon(String iconCode, ImageView view) {
        if (iconCode == null || iconCode.isEmpty()) {
            view.setImage(null);
            return;
        }
        String url = "http://openweathermap.org/img/wn/" + iconCode + "@2x.png";
        new Thread(() -> {
            try (InputStream is = new URL(url).openStream()) {
                byte[] bytes = is.readAllBytes();
                Image img = new Image(new ByteArrayInputStream(bytes));
                Platform.runLater(() -> view.setImage(img));
            } catch (Exception e) {
                logger.error("Ошибка загрузки иконки погоды", e);
            }
        }).start();
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}