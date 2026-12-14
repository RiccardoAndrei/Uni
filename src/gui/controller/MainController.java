package gui.controller;

import domain.CererePrietenie;
import domain.StatusCerere;
import domain.User;

import exceptions.RepositoryException;
import exceptions.ServiceException;
import exceptions.ValidationException;

import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.cell.PropertyValueFactory;

import javafx.stage.Modality;
import javafx.stage.Stage;

import service.CererePrietenieService;
import service.RaportService;
import service.UserService;

import util.paging.Page;
import util.paging.Pageable;
import util.observer.Observer;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * Main JavaFX controller for users, friends,
 * friendship requests and reports.
 */
public class MainController implements Observer {

    @FXML
    private TableView<User> userTable;

    @FXML
    private TableColumn<User, Long> userIdColumn;

    @FXML
    private TableColumn<User, String> firstNameColumn;

    @FXML
    private TableColumn<User, String> lastNameColumn;

    @FXML
    private TableColumn<User, String> cityColumn;

    @FXML
    private TableColumn<User, String> emailColumn;

    @FXML
    private TableColumn<User, LocalDate> birthDateColumn;

    @FXML
    private TableView<User> friendsTable;

    @FXML
    private TableColumn<User, Long> friendIdColumn;

    @FXML
    private TableColumn<User, String> friendFirstNameColumn;

    @FXML
    private TableColumn<User, String> friendLastNameColumn;

    @FXML
    private TableView<CererePrietenie> requestsTable;

    @FXML
    private TableColumn<CererePrietenie, Long> requestIdColumn;

    @FXML
    private TableColumn<CererePrietenie, Long> requestFromColumn;

    @FXML
    private TableColumn<CererePrietenie, StatusCerere>
            requestStatusColumn;

    @FXML
    private TableColumn<CererePrietenie, LocalDateTime>
            requestDateColumn;

    @FXML
    private Label currentUserLabel;

    @FXML
    private Label usersPageLabel;

    @FXML
    private Label friendsPageLabel;

    @FXML
    private Button previousUsersButton;

    @FXML
    private Button nextUsersButton;

    @FXML
    private Button previousFriendsButton;

    @FXML
    private Button nextFriendsButton;

    @FXML
    private Button editUserButton;

    @FXML
    private Button deleteUserButton;

    @FXML
    private Button sendRequestButton;

    @FXML
    private Button approveButton;

    @FXML
    private Button rejectButton;

    private final ObservableList<User> users =
            FXCollections.observableArrayList();

    private final ObservableList<User> friends =
            FXCollections.observableArrayList();

    private final ObservableList<CererePrietenie> requests =
            FXCollections.observableArrayList();

    private UserService userService;

    private CererePrietenieService requestService;

    private RaportService raportService;

    private Stage stage;

    private int pageSize;

    private int usersPageNumber = 0;

    private int friendsPageNumber = 0;

    /**
     * Initializes JavaFX tables, columns,
     * buttons and selection listeners.
     */
    @FXML
    public void initialize() {

        // Users table columns
        userIdColumn.setCellValueFactory(
                new PropertyValueFactory<>("id")
        );

        firstNameColumn.setCellValueFactory(
                new PropertyValueFactory<>("firstName")
        );

        lastNameColumn.setCellValueFactory(
                new PropertyValueFactory<>("lastName")
        );

        cityColumn.setCellValueFactory(
                new PropertyValueFactory<>("city")
        );

        emailColumn.setCellValueFactory(
                new PropertyValueFactory<>("email")
        );

        birthDateColumn.setCellValueFactory(
                new PropertyValueFactory<>("birthDate")
        );


        // Friends table columns
        friendIdColumn.setCellValueFactory(
                new PropertyValueFactory<>("id")
        );

        friendFirstNameColumn.setCellValueFactory(
                new PropertyValueFactory<>("firstName")
        );

        friendLastNameColumn.setCellValueFactory(
                new PropertyValueFactory<>("lastName")
        );


        // Friendship requests table columns
        requestIdColumn.setCellValueFactory(
                new PropertyValueFactory<>("id")
        );

        requestFromColumn.setCellValueFactory(
                new PropertyValueFactory<>("fromId")
        );

        requestStatusColumn.setCellValueFactory(
                new PropertyValueFactory<>("status")
        );

        requestDateColumn.setCellValueFactory(
                new PropertyValueFactory<>("date")
        );


        // Connect ObservableLists to TableViews
        userTable.setItems(users);

        friendsTable.setItems(friends);

        requestsTable.setItems(requests);


        // Fill the table width.
        userTable.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
        );


        // Use fixed row height for the users table.
        userTable.setFixedCellSize(30);


        // Disable Edit when no user is selected.
        editUserButton.disableProperty().bind(
                userTable.getSelectionModel()
                        .selectedItemProperty()
                        .isNull()
        );


        // Disable Delete when no user is selected.
        deleteUserButton.disableProperty().bind(
                userTable.getSelectionModel()
                        .selectedItemProperty()
                        .isNull()
        );


        // Disable Send Request when no user is selected.
        sendRequestButton.disableProperty().bind(
                userTable.getSelectionModel()
                        .selectedItemProperty()
                        .isNull()
        );


        // Disable Approve when no pending request is selected.
        approveButton.disableProperty().bind(
                Bindings.createBooleanBinding(
                        this::noPendingRequestSelected,

                        userTable.getSelectionModel()
                                .selectedItemProperty(),

                        requestsTable.getSelectionModel()
                                .selectedItemProperty()
                )
        );


        // Disable Reject when no pending request is selected.
        rejectButton.disableProperty().bind(
                Bindings.createBooleanBinding(
                        this::noPendingRequestSelected,

                        userTable.getSelectionModel()
                                .selectedItemProperty(),

                        requestsTable.getSelectionModel()
                                .selectedItemProperty()
                )
        );


        // Reload friends and requests when selecting another user.
        userTable.getSelectionModel()
                .selectedItemProperty()
                .addListener((observable, oldUser, newUser) -> {

                    friendsPageNumber = 0;

                    refreshFriendsAndRequests();
                });
    }


    /**
     * Injects services and subscribes the controller
     * to service notifications.
     *
     * @param userService service for users
     * @param requestService service for friendship requests
     * @param pageSize number of elements per page
     * @param stage main application window
     */
    public void setServices(
            UserService userService,
            CererePrietenieService requestService,
            int pageSize,
            Stage stage) {

        if (pageSize <= 0) {
            throw new IllegalArgumentException(
                    "Page size must be positive."
            );
        }

        this.userService = Objects.requireNonNull(userService);
        this.requestService = Objects.requireNonNull(requestService);
        this.pageSize = pageSize;
        this.stage = Objects.requireNonNull(stage);

        userService.addObserver(this);

        requestService.addObserver(this);

        refreshUsers();
    }


    /**
     * Receives the report service created in StartApplication.
     *
     * @param raportService reports service
     */
    public void setRaportService(RaportService raportService) {

        this.raportService =
                Objects.requireNonNull(raportService);
    }


    /**
     * Checks whether a pending friendship request
     * is selected for the current user.
     *
     * @return true if approval/rejection must be disabled
     */
    private boolean noPendingRequestSelected() {

        User selectedUser =
                userTable.getSelectionModel().getSelectedItem();

        CererePrietenie selectedRequest =
                requestsTable.getSelectionModel().getSelectedItem();

        return selectedUser == null
                || selectedRequest == null
                || selectedRequest.getStatus() != StatusCerere.PENDING;
    }


    /**
     * Calculates the total number of pages.
     *
     * @param totalElements total number of elements
     * @return number of pages, minimum one
     */
    private int calculatePages(int totalElements) {

        return Math.max(
                1,
                (int) (((long) totalElements + pageSize - 1)
                        / pageSize)
        );
    }

    /**
     * Reloads the current page of users from PostgreSQL.
     */
    private void refreshUsers() {

        if (userService == null) {
            return;
        }

        User previousSelection =
                userTable.getSelectionModel().getSelectedItem();

        Long previousId = previousSelection == null
                ? null
                : previousSelection.getId();

        Page<User> page = userService.getUsersOnPage(
                new Pageable(usersPageNumber, pageSize)
        );

        int totalPages = calculatePages(
                page.getTotalNumberOfElements()
        );

        // Return to the last valid page if necessary.
        if (usersPageNumber >= totalPages) {

            usersPageNumber = totalPages - 1;

            page = userService.getUsersOnPage(
                    new Pageable(usersPageNumber, pageSize)
            );
        }

        users.clear();

        page.getElementsOnPage().forEach(users::add);

        double tableHeight =
                32 + Math.max(1, users.size())
                        * userTable.getFixedCellSize();

        userTable.setPrefHeight(tableHeight);
        userTable.setMinHeight(tableHeight);
        userTable.setMaxHeight(tableHeight);


        // Restore the previously selected user if still visible.
        if (previousId != null) {

            users.stream()
                    .filter(user ->
                            previousId.equals(user.getId()))
                    .findFirst()
                    .ifPresent(user ->
                            userTable.getSelectionModel().select(user)
                    );
        }


        usersPageLabel.setText(
                "Pagina " + (usersPageNumber + 1)
                        + " din " + totalPages
        );


        previousUsersButton.setDisable(
                usersPageNumber == 0
        );

        nextUsersButton.setDisable(
                usersPageNumber + 1 >= totalPages
        );


        refreshFriendsAndRequests();
    }


    /**
     * Reloads friends and received requests
     * for the selected user.
     */
    private void refreshFriendsAndRequests() {

        if (userService == null || requestService == null) {
            return;
        }

        User selected =
                userTable.getSelectionModel().getSelectedItem();


        if (selected == null) {

            currentUserLabel.setText(
                    "Selectează un utilizator din tabel."
            );

            friends.clear();
            requests.clear();

            friendsPageLabel.setText("Pagina 0 din 0");

            previousFriendsButton.setDisable(true);
            nextFriendsButton.setDisable(true);

            return;
        }


        currentUserLabel.setText(
                "Utilizator curent: "
                        + selected.getFirstName() + " "
                        + selected.getLastName()
                        + " (ID " + selected.getId() + ")"
        );


        Page<User> page = userService.getFriendsOnPage(
                selected.getId(),
                new Pageable(friendsPageNumber, pageSize)
        );

        int totalPages = calculatePages(
                page.getTotalNumberOfElements()
        );


        if (friendsPageNumber >= totalPages) {

            friendsPageNumber = totalPages - 1;

            page = userService.getFriendsOnPage(
                    selected.getId(),
                    new Pageable(friendsPageNumber, pageSize)
            );
        }


        friends.clear();

        page.getElementsOnPage().forEach(friends::add);


        friendsPageLabel.setText(
                "Pagina " + (friendsPageNumber + 1)
                        + " din " + totalPages
        );


        previousFriendsButton.setDisable(
                friendsPageNumber == 0
        );

        nextFriendsButton.setDisable(
                friendsPageNumber + 1 >= totalPages
        );


        requests.setAll(
                requestService.getReceived(selected.getId())
        );
    }


    /**
     * Receives Observer notifications
     * and updates the JavaFX tables.
     */
    @Override
    public void update() {

        refreshUsers();
    }


    /**
     * Opens the previous page of users.
     */
    @FXML
    private void onPreviousUsers() {

        if (usersPageNumber > 0) {

            usersPageNumber--;

            refreshUsers();
        }
    }


    /**
     * Opens the next page of users.
     */
    @FXML
    private void onNextUsers() {

        usersPageNumber++;

        refreshUsers();
    }


    /**
     * Opens the previous page of friends.
     */
    @FXML
    private void onPreviousFriends() {

        if (friendsPageNumber > 0) {

            friendsPageNumber--;

            refreshFriendsAndRequests();
        }
    }


    /**
     * Opens the next page of friends.
     */
    @FXML
    private void onNextFriends() {

        friendsPageNumber++;

        refreshFriendsAndRequests();
    }

    /**
     * Opens the user form for adding or editing a user.
     *
     * @param editingUser user to edit, or null for a new user
     */
    private void openForm(User editingUser) {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/gui/user-form.fxml"
                    )
            );

            Parent root = loader.load();

            Stage dialog = new Stage();

            dialog.setTitle(
                    editingUser == null
                            ? "Adăugare utilizator"
                            : "Modificare utilizator"
            );

            dialog.initOwner(stage);
            dialog.initModality(Modality.WINDOW_MODAL);

            dialog.setScene(new Scene(root));

            UserFormController controller =
                    loader.getController();

            controller.setService(
                    userService,
                    editingUser,
                    dialog
            );

            dialog.showAndWait();

        } catch (IOException e) {

            MessageAlert.error(
                    "Nu pot deschide formularul: "
                            + e.getMessage()
            );
        }
    }


    /**
     * Opens the form for adding a user.
     */
    @FXML
    private void onAddUser() {

        openForm(null);
    }


    /**
     * Opens the form for editing the selected user.
     */
    @FXML
    private void onEditUser() {

        User selected =
                userTable.getSelectionModel().getSelectedItem();

        if (selected != null) {

            openForm(selected);
        }
    }


    /**
     * Deletes the selected user after confirmation.
     */
    @FXML
    private void onDeleteUser() {

        User selected =
                userTable.getSelectionModel().getSelectedItem();

        if (selected == null) {
            return;
        }


        if (!MessageAlert.confirm(
                "Ștergi utilizatorul "
                        + selected.getFirstName() + " "
                        + selected.getLastName() + "?")) {

            return;
        }


        try {

            userService.removeUser(selected.getId());

            MessageAlert.info(
                    "Utilizator șters."
            );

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
     * Sends a friendship request from the selected user.
     */
    @FXML
    private void onSendRequest() {

        User sender =
                userTable.getSelectionModel().getSelectedItem();

        if (sender == null) {
            return;
        }


        TextInputDialog dialog = new TextInputDialog();

        dialog.setTitle("Cerere de prietenie");

        dialog.setHeaderText(
                "Trimite cerere de la "
                        + sender.getFirstName()
        );

        dialog.setContentText(
                "ID-ul utilizatorului invitat:"
        );


        Optional<String> answer = dialog.showAndWait();

        if (answer.isEmpty()) {
            return;
        }


        try {

            Long recipientId = Long.valueOf(
                    answer.get().trim()
            );

            requestService.sendRequest(
                    sender.getId(),
                    recipientId
            );

            MessageAlert.info(
                    "Cerere trimisă. Status: PENDING."
            );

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
     * Responds to a selected friendship request.
     *
     * @param approve true for approval, false for rejection
     */
    private void answerSelectedRequest(boolean approve) {

        User currentUser =
                userTable.getSelectionModel().getSelectedItem();

        CererePrietenie request =
                requestsTable.getSelectionModel().getSelectedItem();

        if (currentUser == null || request == null) {
            return;
        }


        try {

            requestService.respond(
                    request.getId(),
                    currentUser.getId(),
                    approve
            );

            MessageAlert.info(
                    approve
                            ? "Cerere aprobată."
                            : "Cerere respinsă."
            );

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
     * Approves the selected friendship request.
     */
    @FXML
    private void onApprove() {

        answerSelectedRequest(true);
    }


    /**
     * Rejects the selected friendship request.
     */
    @FXML
    private void onReject() {

        answerSelectedRequest(false);
    }

    /**
     * Opens the reports window for the selected user.
     * Displays the root cause if loading the FXML fails.
     */
    @FXML
    private void onOpenReports() {

        User selected =
                userTable.getSelectionModel().getSelectedItem();


        if (selected == null) {

            MessageAlert.info(
                    "Selectează mai întâi un utilizator."
            );

            return;
        }


        if (raportService == null) {

            MessageAlert.error(
                    "Serviciul de rapoarte nu este configurat."
            );

            return;
        }


        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/gui/rapoarte-view.fxml"
                    )
            );

            Parent root = loader.load();

            RapoarteController controller =
                    loader.getController();

            controller.setData(
                    raportService,
                    selected
            );


            Stage dialog = new Stage();

            dialog.setTitle("Rapoarte – Lab 8");

            dialog.initOwner(stage);

            dialog.initModality(Modality.WINDOW_MODAL);

            dialog.setScene(
                    new Scene(root, 900, 530)
            );

            dialog.showAndWait();

        } catch (IOException e) {

            // Find the actual cause of the FXML loading failure.
            Throwable cauza = e;

            while (cauza.getCause() != null
                    && cauza.getCause() != cauza) {

                cauza = cauza.getCause();
            }

            String mesaj = cauza.getMessage();

            if (mesaj == null || mesaj.isBlank()) {
                mesaj = "Nu sunt disponibile detalii suplimentare.";
            }

            MessageAlert.error(
                    "Nu pot deschide fereastra de rapoarte:\n\n"
                            + cauza.getClass().getSimpleName()
                            + ": " + mesaj
            );
        }
    }

    /**
     * Removes observer subscriptions when the window closes.
     */
    public void dispose() {

        if (userService != null) {

            userService.removeObserver(this);
        }

        if (requestService != null) {

            requestService.removeObserver(this);
        }
    }
}
