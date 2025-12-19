package weatherapp;

import weatherapp.model.City;

import java.io.*;

public class CityStorage {

    private static final String FILE_PATH = "data/last_city.txt";

    public CityStorage() {
        File dir = new File("data");
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    public void saveCity(City city) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(FILE_PATH))) {
            writer.write(city.getName() + ";" + city.getCountry() + ";" + city.getLat() + ";" + city.getLon());
        } catch (IOException e) {
            // логировать ошибку будет логгер из внешнего класса
        }
    }

    public City loadCity() {
        File file = new File(FILE_PATH);
        if (!file.exists()) {
            return null;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(FILE_PATH))) {
            String line = reader.readLine();
            if (line == null || line.isEmpty()) return null;

            String[] parts = line.split(";");
            if (parts.length < 4) return null;

            String name = parts[0];
            String country = parts[1];
            double lat = Double.parseDouble(parts[2]);
            double lon = Double.parseDouble(parts[3]);

            return new City(name, country, lat, lon);
        } catch (IOException | NumberFormatException e) {
            return null;
        }
    }
}