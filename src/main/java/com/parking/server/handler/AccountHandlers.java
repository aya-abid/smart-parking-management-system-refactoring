package com.parking.server.handler;

import com.parking.common.Protocol;
import com.parking.server.DbLoader;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Properties;

/** Login and change password, for admins and employees. */
public class AccountHandlers {

    public String adminLogin(Properties params, Properties files) throws SQLException {
        return found("SELECT 1 FROM admin WHERE username = ? AND password = ?",
                params.getProperty("username"), params.getProperty("password"));
    }

    public String employeeLogin(Properties params, Properties files) throws SQLException {
        return found("SELECT 1 FROM employee WHERE empid = ? AND password = ?",
                params.getProperty("empid"), params.getProperty("password"));
    }

    public String adminChangePassword(Properties params, Properties files) throws SQLException {
        return changePassword("UPDATE admin SET password = ? WHERE username = ? AND password = ?",
                params.getProperty("newpass"), params.getProperty("username"), params.getProperty("oldpass"));
    }

    public String employeeChangePassword(Properties params, Properties files) throws SQLException {
        return changePassword("UPDATE employee SET password = ? WHERE empid = ? AND password = ?",
                params.getProperty("newpassword"), params.getProperty("eid"), params.getProperty("oldpassword"));
    }

    private String found(String sql, String account, String password) throws SQLException {
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, account);
            statement.setString(2, password);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Protocol.SUCCESS : Protocol.FAILED;
            }
        }
    }

    private String changePassword(String sql, String newPassword, String account, String oldPassword)
            throws SQLException {
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newPassword);
            statement.setString(2, account);
            statement.setString(3, oldPassword);
            return statement.executeUpdate() == 1 ? Protocol.SUCCESS : Protocol.FAILED;
        }
    }
}
