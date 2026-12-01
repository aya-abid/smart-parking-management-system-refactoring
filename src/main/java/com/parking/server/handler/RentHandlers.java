package com.parking.server.handler;

import com.parking.common.Protocol;
import com.parking.server.DbLoader;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Properties;

/** Rent per hour of each vehicle type. */
public class RentHandlers {

    public String addRent(Properties params, Properties files) throws SQLException {
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO vehiclerent (vehicletype, rentperhour) VALUES (?, ?)")) {
            statement.setString(1, params.getProperty("vehicletype"));
            statement.setInt(2, Integer.parseInt(params.getProperty("rentperhour")));
            statement.executeUpdate();
            return Protocol.SUCCESS;
        } catch (SQLIntegrityConstraintViolationException e) {
            if (e.getErrorCode() == 1062) {
                return Protocol.DUPLICATE;
            }
            throw e;
        }
    }

    public String getRents(Properties params, Properties files) throws SQLException {
        StringBuilder answer = new StringBuilder();
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT vehicletype, rentperhour FROM vehiclerent");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                answer.append(result.getString("vehicletype")).append(Protocol.COMMA)
                        .append(result.getInt("rentperhour")).append(Protocol.ROW);
            }
        }
        return answer.toString();
    }

    public String deleteRent(Properties params, Properties files) throws SQLException {
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM vehiclerent WHERE vehicletype = ?")) {
            statement.setString(1, params.getProperty("vehicletype"));
            return statement.executeUpdate() == 1 ? Protocol.SUCCESS : Protocol.FAILED;
        }
    }
}
