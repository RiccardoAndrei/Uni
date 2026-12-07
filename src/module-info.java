module socialnetwork {
    requires java.sql;
    requires javafx.controls;
    requires javafx.fxml;
    requires org.postgresql.jdbc;

    opens gui.controller to javafx.fxml;
    opens domain to javafx.base;

    exports gui;
}
