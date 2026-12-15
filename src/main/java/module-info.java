@SuppressWarnings("module")
module edu.fcai.os2.make_square_multithreading_game {
    requires javafx.controls;
    requires javafx.fxml;
    requires transitive javafx.graphics;

    opens edu.fcai.os2.make_square_multithreading_game.ui to javafx.fxml;

    exports edu.fcai.os2.make_square_multithreading_game;
    exports edu.fcai.os2.make_square_multithreading_game.model;
    exports edu.fcai.os2.make_square_multithreading_game.solver;
    exports edu.fcai.os2.make_square_multithreading_game.ui;
}
