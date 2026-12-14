package gui;

import domain.CererePrietenie;
import domain.Friendship;
import domain.StatusCerere;
import domain.Tuple;
import domain.User;

import exceptions.RepositoryException;
import exceptions.ValidationException;

import gui.controller.MainController;
import gui.controller.MessageAlert;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import repository.Repository;
import repository.RepositoryType;
import repository.db.CererePrietenieDbRepository;
import repository.factory.RepositoryFactory;

import service.CererePrietenieService;
import service.RaportService;
import service.UserService;

import validation.FriendshipValidator;
import validation.UserValidator;
import validation.Validator;

import java.io.IOException;

/**
 * JavaFX application entry point.
 */
public class StartApplication extends Application {

    /**
     * Creates services and opens the main JavaFX window.
     *
     * @param stage primary application stage
     */
    @Override
    public void start(Stage stage) {

        try {
            RepositoryFactory factory =
                    new RepositoryFactory();

            if (factory.getType() != RepositoryType.DATABASE) {
                throw new IllegalStateException(
                        "Lab 8 GUI requires repository.type=DATABASE."
                );
            }

            Validator<User> userValidator =
                    new UserValidator(true)
                            .andThen(user -> {
                                if (user.getFirstName().length() > 50
                                        || user.getLastName().length() > 50) {

                                    throw new ValidationException(
                                            "Names must have at most "
                                                    + "50 characters."
                                    );
                                }
                            });

            Repository<Long, User> userRepository =
                    factory.createUtilizatorRepository(
                            userValidator
                    );

            Repository<Tuple<Long, Long>, Friendship>
                    friendshipRepository =
                    factory.createPrietenieRepository(
                            new FriendshipValidator()
                    );

            Validator<CererePrietenie> requestValidator =
                    request -> {

                        if (request == null) {
                            throw new ValidationException(
                                    "Request cannot be null."
                            );
                        }

                        if (request.getFromId() == null
                                || request.getToId() == null
                                || request.getFromId() <= 0
                                || request.getToId() <= 0) {

                            throw new ValidationException(
                                    "Invalid user IDs in request."
                            );
                        }

                        if (request.getFromId()
                                .equals(request.getToId())) {

                            throw new ValidationException(
                                    "Cannot request friendship with yourself."
                            );
                        }

                        if (request.getStatus() == null
                                || request.getDate() == null) {

                            throw new ValidationException(
                                    "Status and date are required."
                            );
                        }
                    };

            CererePrietenieDbRepository requestRepository =
                    factory.createCererePrietenieRepository(
                            requestValidator
                    );

            UserService userService = new UserService(
                    userRepository,
                    friendshipRepository,
                    userValidator
            );

            CererePrietenieService requestService =
                    new CererePrietenieService(
                            requestRepository,
                            userRepository,
                            friendshipRepository
                    );

            RaportService raportService = new RaportService(
                    userRepository,
                    friendshipRepository,
                    requestRepository
            );

            FXMLLoader loader = new FXMLLoader(
                    StartApplication.class.getResource(
                            "/gui/main-view.fxml"
                    )
            );

            Parent root = loader.load();

            Scene scene = new Scene(root, 1150, 780);

            String css = StartApplication.class
                    .getResource("/gui/style.css")
                    .toExternalForm();

            scene.getStylesheets().add(css);

            stage.setTitle("Rețea de socializare – Lab 8");
            stage.setScene(scene);
            stage.setMinWidth(950);
            stage.setMinHeight(650);

            MainController controller =
                    loader.getController();

            controller.setServices(
                    userService,
                    requestService,
                    factory.getPageSize(),
                    stage
            );

            controller.setRaportService(raportService);

            stage.setOnCloseRequest(event ->
                    controller.dispose()
            );

            stage.show();

        } catch (RepositoryException e) {
            MessageAlert.error(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.error(e.getMessage());

        } catch (IllegalStateException e) {
            MessageAlert.error(e.getMessage());

        } catch (IOException e) {
            MessageAlert.error(
                    "Cannot load JavaFX window: " + e.getMessage()
            );
        }
    }

    /**
     * Launches the application.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
