package gui.controller;

import domain.User;

import exceptions.RepositoryException;
import exceptions.ServiceException;
import exceptions.ValidationException;

import javafx.fxml.FXML;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import service.UserService;

import java.time.LocalDate;

/**
 * Controller for adding and editing users.
 */
public class UserFormController {

    @FXML
    private Label formTitle;

    @FXML
    private TextField firstNameField;

    @FXML
    private TextField lastNameField;

    @FXML
    private TextField cityField;

    @FXML
    private TextField emailField;

    @FXML
    private DatePicker birthDatePicker;

    private UserService userService;
    private User editingUser;
    private Stage dialogStage;

    /**
     * Configures the form for adding or editing a user.
     *
     * @param userService service used for saving
     * @param editingUser selected user, or null for a new user
     * @param dialogStage form window
     */
    public void setService(
            UserService userService,
            User editingUser,
            Stage dialogStage) {

        this.userService = userService;
        this.editingUser = editingUser;
        this.dialogStage = dialogStage;

        if (editingUser == null) {
            formTitle.setText("Adăugare utilizator");
            return;
        }

        formTitle.setText(
                "Modificare utilizator #" + editingUser.getId()
        );

        firstNameField.setText(editingUser.getFirstName());
        lastNameField.setText(editingUser.getLastName());
        cityField.setText(editingUser.getCity());
        emailField.setText(editingUser.getEmail());
        birthDatePicker.setValue(editingUser.getBirthDate());
    }

    /**
     * Saves the user through UserService.
     */
    @FXML
    private void onSave() {

        try {
            String firstName = firstNameField.getText().trim();
            String lastName = lastNameField.getText().trim();
            String city = cityField.getText().trim();
            String email = emailField.getText().trim();
            LocalDate birthDate = birthDatePicker.getValue();

            if (editingUser == null) {
                User saved = userService.addUser(
                        null,
                        firstName,
                        lastName,
                        city,
                        email,
                        birthDate
                );

                MessageAlert.info(
                        "Utilizator adăugat cu ID-ul "
                                + saved.getId()
                );

            } else {
                userService.updateUser(
                        editingUser.getId(),
                        firstName,
                        lastName,
                        city,
                        email,
                        birthDate
                );

                MessageAlert.info(
                        "Utilizator modificat cu succes."
                );
            }

            dialogStage.close();

        } catch (ValidationException e) {
            MessageAlert.error(e.getMessage());

        } catch (RepositoryException e) {
            MessageAlert.error(e.getMessage());

        } catch (ServiceException e) {
            MessageAlert.error(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.error(e.getMessage());
        }
    }

    /**
     * Closes the form without saving.
     */
    @FXML
    private void onCancel() {
        dialogStage.close();
    }
}