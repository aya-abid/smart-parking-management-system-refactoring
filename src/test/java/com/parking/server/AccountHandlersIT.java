package com.parking.server;

import com.parking.server.handler.AccountHandlers;
import com.parking.server.handler.EmployeeHandlers;
import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountHandlersIT extends MySqlIntegrationSupport {

    private final AccountHandlers accounts = new AccountHandlers();
    private final Properties files = new Properties();

    @Test
    void injectedAdminUsernameCannotBypassLogin() throws Exception {
        assertEquals("failed", accounts.adminLogin(
                params("username", "admin' OR '1'='1' -- ", "password", "wrong"), files));
    }

    @Test
    void adminLoginRequiresTheMatchingPassword() throws Exception {
        assertEquals("success", accounts.adminLogin(params("username", "admin", "password", "admin-pass"), files));
        assertEquals("failed", accounts.adminLogin(params("username", "admin", "password", "wrong"), files));
        assertEquals("failed", accounts.adminLogin(
                params("username", "admin", "password", "' OR '1'='1' -- "), files));
    }

    @Test
    void injectedPasswordChangeCannotTakeOverAdminAccounts() throws Exception {
        assertEquals("failed", accounts.adminChangePassword(params(
                "username", "admin' OR '1'='1' -- ", "oldpass", "wrong", "newpass", "hacked"), files));
        assertEquals("failed", accounts.adminChangePassword(params(
                "username", "admin", "oldpass", "' OR '1'='1' -- ", "newpass", "hacked"), files));
        assertEquals("success", accounts.adminLogin(params("username", "admin", "password", "admin-pass"), files));
        assertEquals("success", accounts.adminLogin(params("username", "other", "password", "other-pass"), files));
    }

    @Test
    void adminCanStoreAQuotedPasswordWithoutChangingOtherAccounts() throws Exception {
        String password = "new' OR '1'='1' -- ";
        assertEquals("success", accounts.adminChangePassword(params(
                "username", "admin", "oldpass", "admin-pass", "newpass", password), files));
        assertEquals("success", accounts.adminLogin(params("username", "admin", "password", password), files));
        assertEquals("failed", accounts.adminLogin(params("username", "admin", "password", "admin-pass"), files));
        assertEquals("success", accounts.adminLogin(params("username", "other", "password", "other-pass"), files));
    }

    @Test
    void employeeLoginRejectsInjectedIdsAndPasswords() throws Exception {
        addEmployee("101", "employee-pass");
        assertEquals("success", accounts.employeeLogin(params("empid", "101", "password", "employee-pass"), files));
        assertEquals("failed", accounts.employeeLogin(
                params("empid", "101' OR '1'='1' -- ", "password", "wrong"), files));
        assertEquals("failed", accounts.employeeLogin(
                params("empid", "101", "password", "' OR '1'='1' -- "), files));
    }

    @Test
    void injectedPasswordChangeCannotTakeOverEmployeeAccounts() throws Exception {
        addEmployee("101", "employee-pass");
        addEmployee("102", "other-pass");
        assertEquals("failed", accounts.employeeChangePassword(params(
                "eid", "101' OR '1'='1' -- ", "oldpassword", "wrong", "newpassword", "hacked"), files));
        assertEquals("failed", accounts.employeeChangePassword(params(
                "eid", "101", "oldpassword", "' OR '1'='1' -- ", "newpassword", "hacked"), files));
        assertEquals("success", accounts.employeeLogin(params("empid", "101", "password", "employee-pass"), files));
        assertEquals("success", accounts.employeeLogin(params("empid", "102", "password", "other-pass"), files));
    }

    @Test
    void employeeCanChangeOnlyTheirOwnPassword() throws Exception {
        addEmployee("101", "employee-pass");
        addEmployee("102", "other-pass");
        assertEquals("success", accounts.employeeChangePassword(params(
                "eid", "101", "oldpassword", "employee-pass", "newpassword", "employee's new pass"), files));
        assertEquals("success", accounts.employeeLogin(params("empid", "101", "password", "employee's new pass"), files));
        assertEquals("failed", accounts.employeeLogin(params("empid", "101", "password", "employee-pass"), files));
        assertEquals("success", accounts.employeeLogin(params("empid", "102", "password", "other-pass"), files));
    }

    private void addEmployee(String id, String password) throws Exception {
        EmployeeHandlers employees = new EmployeeHandlers((uploaded, fields, field, directory) -> "photo.jpg");
        assertEquals("success", employees.addEmployee(params("employeeid", id, "password", password,
                "name", "Employee", "fathername", "Parent", "address", "Street", "mobile", "1234567890"), files));
    }
}
