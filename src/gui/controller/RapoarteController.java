package gui.controller;

import domain.User;
import exceptions.RepositoryException;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import javafx.fxml.FXML;

import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;

import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import service.RaportService;

import service.rapoarte.IstoricEveniment;
import service.rapoarte.StatisticiRaport;
import service.rapoarte.SugestiePrietenie;
import service.rapoarte.UserStat;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * JavaFX controller for the four on-demand reports.
 */
public class RapoarteController {

    @FXML private Label currentUserLabel;

    // R1 - History
    @FXML private DatePicker fromDatePicker;
    @FXML private DatePicker toDatePicker;

    @FXML private TableView<IstoricEveniment> historyTable;

    @FXML private TableColumn<IstoricEveniment, String>
            dateColumn;

    @FXML private TableColumn<IstoricEveniment, String>
            typeColumn;

    @FXML private TableColumn<IstoricEveniment, String>
            detailsColumn;

    @FXML private TableColumn<IstoricEveniment, String>
            statusColumn;

    // R2 - Top users
    @FXML private Spinner<Integer> topNSpinner;

    @FXML private TableView<UserStat> topTable;

    @FXML private TableColumn<UserStat, String> topIdColumn;

    @FXML private TableColumn<UserStat, String> topNameColumn;

    @FXML private TableColumn<UserStat, String> topCountColumn;

    // R3 - Friend suggestions
    @FXML private TableView<SugestiePrietenie> suggestionsTable;

    @FXML private TableColumn<SugestiePrietenie, String>
            suggestionIdColumn;

    @FXML private TableColumn<SugestiePrietenie, String>
            suggestionNameColumn;

    @FXML private TableColumn<SugestiePrietenie, String>
            mutualCountColumn;

    // R4 - Statistics
    @FXML private PieChart statusPieChart;

    @FXML private BarChart<String, Number> friendshipsBarChart;

    private final ObservableList<IstoricEveniment> history =
            FXCollections.observableArrayList();

    private final ObservableList<UserStat> topUsers =
            FXCollections.observableArrayList();

    private final ObservableList<SugestiePrietenie> suggestions =
            FXCollections.observableArrayList();

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private RaportService raportService;
    private User currentUser;

    /**
     * Connects table columns to report records
     * and initializes JavaFX controls.
     */
    @FXML
    private void initialize() {

        // R1 - History table
        dateColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        cell.getValue().data().format(DATE_FORMAT)
                )
        );

        typeColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        cell.getValue().tip()
                )
        );

        detailsColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        cell.getValue().detalii()
                )
        );

        statusColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        cell.getValue().status() == null
                                ? "—"
                                : cell.getValue().status().name()
                )
        );

        historyTable.setItems(history);

        historyTable.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
        );

        // R2 - Top users
        topNSpinner.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(
                        1, 1_000_000, 3
                )
        );

        topNSpinner.setEditable(true);

        topIdColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        String.valueOf(
                                cell.getValue().user().getId()
                        )
                )
        );

        topNameColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        fullName(cell.getValue().user())
                )
        );

        topCountColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        String.valueOf(
                                cell.getValue().nrPrieteni()
                        )
                )
        );

        topTable.setItems(topUsers);

        topTable.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
        );

        // R3 - Suggestions
        suggestionIdColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        String.valueOf(
                                cell.getValue().user().getId()
                        )
                )
        );

        suggestionNameColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        fullName(cell.getValue().user())
                )
        );

        mutualCountColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        String.valueOf(
                                cell.getValue().nrPrieteniComuni()
                        )
                )
        );

        suggestionsTable.setItems(suggestions);

        suggestionsTable.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
        );

        // R4 - Statistics
        friendshipsBarChart.setLegendVisible(false);
    }

    /**
     * Receives the report service and the selected user.
     *
     * @param raportService report service
     * @param currentUser selected user
     */
    public void setData(
            RaportService raportService,
            User currentUser) {

        this.raportService =
                Objects.requireNonNull(raportService);

        this.currentUser =
                Objects.requireNonNull(currentUser);

        currentUserLabel.setText(
                "Utilizator curent: "
                        + fullName(currentUser)
                        + " (ID " + currentUser.getId() + ")"
        );
    }

    private static String fullName(User user) {
        return user.getFirstName() + " " + user.getLastName();
    }

    /**
     * R1: Generates the selected user's history
     * in an inclusive date range.
     */
    @FXML
    private void onGenerateHistory() {

        LocalDate deLa = fromDatePicker.getValue();
        LocalDate panaLa = toDatePicker.getValue();

        if (deLa == null || panaLa == null
                || deLa.isAfter(panaLa)) {

            history.clear();

            MessageAlert.error(
                    "Alege două date valide. Data de început nu "
                            + "poate depăși data de sfârșit."
            );

            return;
        }

        try {
            List<IstoricEveniment> rezultat =
                    raportService.istoricPePerioada(
                            currentUser.getId(),
                            deLa,
                            panaLa
                    );

            history.setAll(rezultat);

            if (rezultat.isEmpty()) {
                MessageAlert.info(
                        "Nu există activitate în perioada selectată."
                );
            }

        } catch (RepositoryException e) {
            MessageAlert.error(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.error(e.getMessage());
        }
    }

    /**
     * R2: Shows the N users with the largest
     * number of friends.
     */
    @FXML
    private void onGenerateTop() {

        try {
            topNSpinner.commitValue();

            int n = topNSpinner.getValue();

            List<UserStat> rezultat =
                    raportService.topUtilizatori(n);

            topUsers.setAll(rezultat);

            if (rezultat.isEmpty()) {
                MessageAlert.info(
                        "Nu există utilizatori pentru acest raport."
                );
            }

        } catch (RepositoryException e) {
            MessageAlert.error(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.error(
                    "N invalid: " + e.getMessage()
            );
        }
    }

    /**
     * R3: Shows friends of friends
     * with the number of mutual friends.
     */
    @FXML
    private void onGenerateSuggestions() {

        try {
            List<SugestiePrietenie> rezultat =
                    raportService.sugestiiPrietenie(
                            currentUser.getId()
                    );

            suggestions.setAll(rezultat);

            if (rezultat.isEmpty()) {
                MessageAlert.info(
                        "Nu există sugestii de prietenie "
                                + "pentru acest utilizator."
                );
            }

        } catch (RepositoryException e) {
            MessageAlert.error(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.error(e.getMessage());
        }
    }

    /**
     * R4: Updates the request-status pie chart
     * and monthly-friendships bar chart.
     */
    @FXML
    private void onGenerateStats() {

        try {
            StatisticiRaport raport =
                    raportService.statistici(
                            currentUser.getId()
                    );

            // PieChart - Requests by status
            List<PieChart.Data> sectoare =
                    raport.cereriPeStatus()
                            .stream()
                            .filter(entry -> entry.numar() > 0)
                            .map(entry -> new PieChart.Data(
                                    entry.status().name(),
                                    entry.numar()
                            ))
                            .collect(Collectors.toList());

            statusPieChart.setData(
                    FXCollections.observableArrayList(sectoare)
            );

            // BarChart - New friendships by month
            XYChart.Series<String, Number> serie =
                    new XYChart.Series<>();

            serie.setName("Prietenii noi");

            serie.getData().setAll(
                    raport.prieteniiPeLuna()
                            .stream()
                            .map(entry ->
                                    new XYChart.Data<String, Number>(
                                            entry.luna().toString(),
                                            entry.numar()
                                    )
                            )
                            .collect(Collectors.toList())
            );

            friendshipsBarChart.getData().setAll(serie);

            boolean faraCereri =
                    raport.cereriPeStatus()
                            .stream()
                            .allMatch(entry -> entry.numar() == 0);

            if (faraCereri
                    && raport.prieteniiPeLuna().isEmpty()) {

                MessageAlert.info(
                        "Nu există statistici pentru acest utilizator."
                );
            }

        } catch (RepositoryException e) {
            MessageAlert.error(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.error(e.getMessage());
        }
    }
}
