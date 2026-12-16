package com.gestaofinanceira.view;

import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;

/** Ajusta as grelhas e a navegação ao tamanho atual da janela. */
final class ResponsiveViewLayout {
    private static final int WIDE_LAYOUT = 1120;
    private static final int TWO_COLUMN_LAYOUT = 910;
    private static final int COMPACT_HEIGHT = 800;

    void update(BorderPane activeView, String activeScreen, double width) {
        if (activeView == null || activeScreen == null) {
            return;
        }

        int columns = columnCount(width);
        activeView.getStyleClass().removeAll("compact", "narrow");
        if (columns < 3) activeView.getStyleClass().add("compact");
        if (columns == 1) activeView.getStyleClass().add("narrow");

        if (activeView.lookup("#auth-panels") instanceof GridPane panels) {
            placeSimpleGrid(panels, Math.min(columns, 2));
            show(panels.lookup("#auth-intro"), columns > 1);
            return;
        }

        relayoutSupplementalGrids(activeView, columns);
        if (activeView.lookup("#dashboard-sidebar") instanceof VBox sidebar) {
            int menuWidth = columns == 3 ? 251 : columns == 2 ? 196 : 88;
            sidebar.setPrefWidth(menuWidth);
            if (activeView.getLeft() instanceof ScrollPane scroll) {
                scroll.setPrefWidth(menuWidth);
            }
            for (Node label : sidebar.lookupAll(".menu-text")) show(label, columns > 1);
            for (Node label : sidebar.lookupAll(".menu-short")) show(label, columns == 1);
        }

        if (activeScreen.equals("dashboard")) {
            updateDashboardLayout(activeView, columns);
            return;
        }

        switch (activeScreen) {
            case "budget" -> placeGrid(activeView, "#budget-grid", columns, budgetCells(columns));
            case "settings" -> {
                placeSettingsGrid(activeView, columns);
                placeSimpleGrid((GridPane) activeView.lookup("#settings-alert-grid"), columns == 3 ? 3 : columns);
            }
            case "goals" -> {
                placeGrid(activeView, "#goals-grid", columns, goalCells(columns));
                GridPane goalsGrid = (GridPane) activeView.lookup("#goals-grid");
                if (goalsGrid != null) {
                    int cardsRow = columns == 3 ? 1 : columns == 2 ? 2 : 3;
                    goalsGrid.getRowConstraints().get(cardsRow).setVgrow(Priority.NEVER);
                }
                HBox goalCards = (HBox) activeView.lookup("#goal-cards");
                if (goalCards != null) {
                    goalCards.setSpacing(columns == 1 ? 10 : 16);
                }
                placeFilterGrid(activeView.lookup(".goal-form-grid"), columns);
            }
            case "analysis" -> placeGrid(activeView, "#analysis-grid", columns, analysisCells(columns));
            case "group" -> {
                placeGrid(activeView, "#group-grid", columns, groupCells(columns));
                placeSummaryGrid(activeView.lookup("#group-summary"), columns);
            }
            case "movements" -> placeFilterGrid(activeView.lookup(".filter-grid"), Math.max(2, columns));
            default -> { }
        }
    }

    private void show(Node node, boolean visible) {
        node.setManaged(visible);
        node.setVisible(visible);
    }

    private int[][] budgetCells(int columns) {
        return switch (columns) {
            case 3 -> new int[][] {{0, 0, 1}, {0, 1, 1}, {0, 2, 1}, {1, 0, 2}, {1, 2, 1}};
            case 2 -> new int[][] {{0, 0, 1}, {0, 1, 1}, {1, 0, 1}, {2, 0, 2}, {3, 0, 2}};
            default -> new int[][] {{0, 0, 1}, {1, 0, 1}, {2, 0, 1}, {3, 0, 1}, {4, 0, 1}};
        };
    }

    private void placeSettingsGrid(BorderPane view, int columns) {
        GridPane grid = (GridPane) view.lookup("#settings-grid");
        grid.getColumnConstraints().clear();
        for (int column = 0; column < columns; column++) {
            ColumnConstraints constraint = new ColumnConstraints();
            constraint.setPercentWidth(100.0 / columns);
            constraint.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(constraint);
        }
        grid.getRowConstraints().clear();

        Node preferences = view.lookup("#settings-preferences");
        Node security = view.lookup("#settings-security");
        if (columns == 3) {
            grid.getRowConstraints().add(new RowConstraints());
            GridPane.setRowIndex(preferences, 0);
            GridPane.setColumnIndex(preferences, 0);
            GridPane.setColumnSpan(preferences, 2);
            GridPane.setRowIndex(security, 0);
            GridPane.setColumnIndex(security, 2);
            GridPane.setColumnSpan(security, 1);
        } else if (columns == 2) {
            grid.getRowConstraints().add(new RowConstraints());
            GridPane.setRowIndex(preferences, 0);
            GridPane.setColumnIndex(preferences, 0);
            GridPane.setColumnSpan(preferences, 1);
            GridPane.setRowIndex(security, 0);
            GridPane.setColumnIndex(security, 1);
            GridPane.setColumnSpan(security, 1);
        } else {
            grid.getRowConstraints().addAll(new RowConstraints(), new RowConstraints());
            GridPane.setRowIndex(preferences, 0);
            GridPane.setColumnIndex(preferences, 0);
            GridPane.setColumnSpan(preferences, 1);
            GridPane.setRowIndex(security, 1);
            GridPane.setColumnIndex(security, 0);
            GridPane.setColumnSpan(security, 1);
        }
    }

    private int[][] goalCells(int columns) {
        return switch (columns) {
            case 3 -> new int[][] {{0, 0, 1}, {0, 1, 1}, {0, 2, 1}, {1, 0, 3}, {2, 0, 3}};
            case 2 -> new int[][] {{0, 0, 1}, {0, 1, 1}, {1, 0, 1}, {2, 0, 2}, {3, 0, 2}};
            default -> new int[][] {{0, 0, 1}, {1, 0, 1}, {2, 0, 1}, {3, 0, 1}, {4, 0, 1}};
        };
    }

    private int[][] analysisCells(int columns) {
        return switch (columns) {
            case 3 -> new int[][] {{0, 0, 1}, {0, 1, 1}, {0, 2, 1}, {1, 0, 2}, {1, 2, 1}, {2, 0, 3}};
            case 2 -> new int[][] {{0, 0, 1}, {0, 1, 1}, {1, 0, 1}, {2, 0, 2}, {3, 0, 2}, {4, 0, 2}};
            default -> new int[][] {{0, 0, 1}, {1, 0, 1}, {2, 0, 1}, {3, 0, 1}, {4, 0, 1}, {5, 0, 1}};
        };
    }

    private int[][] groupCells(int columns) {
        return switch (columns) {
            case 3 -> new int[][] {{0, 0, 1}, {0, 1, 1}, {0, 2, 1}, {1, 0, 2}, {1, 2, 1}, {2, 0, 3}};
            case 2 -> new int[][] {{0, 0, 1}, {0, 1, 1}, {1, 0, 1}, {2, 0, 2}, {3, 0, 2}, {4, 0, 2}};
            default -> new int[][] {{0, 0, 1}, {1, 0, 1}, {2, 0, 1}, {3, 0, 1}, {4, 0, 1}, {5, 0, 1}};
        };
    }

    private void placeSummaryGrid(Node node, int columns) {
        if (!(node instanceof GridPane grid)) {
            return;
        }
        int summaryColumns = columns == 3 ? 4 : columns;
        grid.getColumnConstraints().clear();
        for (int column = 0; column < summaryColumns; column++) {
            var constraint = new ColumnConstraints();
            constraint.setPercentWidth(100.0 / summaryColumns);
            grid.getColumnConstraints().add(constraint);
        }
        grid.getRowConstraints().clear();
        int rows = (int) Math.ceil(grid.getChildren().size() / (double) summaryColumns);
        for (int row = 0; row < rows; row++) {
            grid.getRowConstraints().add(new RowConstraints());
        }
        for (int index = 0; index < grid.getChildren().size(); index++) {
            Node item = grid.getChildren().get(index);
            GridPane.setRowIndex(item, index / summaryColumns);
            GridPane.setColumnIndex(item, index % summaryColumns);
        }
    }

    private void placeGrid(BorderPane view, String selector, int columns, int[][] positions) {
        var grid = (GridPane) view.lookup(selector);
        if (grid == null) {
            return;
        }

        grid.getColumnConstraints().clear();
        for (int index = 0; index < columns; index++) {
            var constraint = new ColumnConstraints();
            constraint.setPercentWidth(100.0 / columns);
            grid.getColumnConstraints().add(constraint);
        }
        grid.getRowConstraints().clear();
        int lastRow = positions[positions.length - 1][0];
        for (int row = 0; row <= lastRow; row++) {
            var constraint = new RowConstraints();
            if (row == (columns == 3 ? 1 : lastRow - 1)) {
                constraint.setVgrow(Priority.ALWAYS);
            }
            grid.getRowConstraints().add(constraint);
        }

        for (int index = 0; index < grid.getChildren().size(); index++) {
            Node child = grid.getChildren().get(index);
            int[] position = positions[index];
            GridPane.setRowIndex(child, position[0]);
            GridPane.setColumnIndex(child, position[1]);
            GridPane.setColumnSpan(child, position[2]);
        }
    }

    private void placeFilterGrid(Node node, int columns) {
        if (!(node instanceof GridPane grid)) {
            return;
        }
        int children = grid.getChildren().size();
        int[][] positions = switch (columns) {
            case 3 -> new int[][] {{0, 0, 1}, {0, 1, 1}, {0, 2, 1}, {0, 3, 1}};
            case 2 -> new int[][] {{0, 0, 2}, {1, 0, 1}, {1, 1, 1}, {2, 0, 2}};
            default -> new int[][] {{0, 0, 1}, {1, 0, 1}, {2, 0, 1}, {3, 0, 1}};
        };
        if (children != positions.length) {
            throw new IllegalStateException("A estrutura de campos mudou sem atualizar o mapa responsivo.");
        }

        grid.getColumnConstraints().clear();
        int fieldColumns = columns == 3 ? 4 : columns;
        for (int index = 0; index < fieldColumns; index++) {
            var constraint = new ColumnConstraints();
            if (columns == 3) {
                double[] widths = {36, 25, 23, 16};
                constraint.setPercentWidth(widths[index]);
            } else {
                constraint.setPercentWidth(100.0 / columns);
            }
            grid.getColumnConstraints().add(constraint);
        }
        grid.getRowConstraints().clear();
        for (int row = 0; row <= positions[positions.length - 1][0]; row++) {
            grid.getRowConstraints().add(new RowConstraints());
        }
        for (int index = 0; index < children; index++) {
            Node child = grid.getChildren().get(index);
            int[] position = positions[index];
            GridPane.setRowIndex(child, position[0]);
            GridPane.setColumnIndex(child, position[1]);
            GridPane.setColumnSpan(child, position[2]);
        }

    }

    private void relayoutSupplementalGrids(BorderPane view, int layoutColumns) {
        for (Node node : view.lookupAll(".responsive-grid")) {
            if (node instanceof GridPane grid) {
                placeSimpleGrid(grid, layoutColumns);
            }
        }
        int formColumns = layoutColumns >= 3 ? 2 : layoutColumns;
        for (Node node : view.lookupAll(".form-grid")) {
            if (node instanceof GridPane grid) {
                placeSimpleGrid(grid, formColumns);
            }
        }
    }

    private void placeSimpleGrid(GridPane grid, int columns) {
        columns = Math.min(columns, Math.max(1, grid.getChildren().size()));
        grid.getColumnConstraints().clear();
        for (int column = 0; column < columns; column++) {
            var constraint = new ColumnConstraints();
            constraint.setPercentWidth(100.0 / columns);
            constraint.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(constraint);
        }
        grid.getRowConstraints().clear();
        int rows = (int) Math.ceil(grid.getChildren().size() / (double) columns);
        for (int row = 0; row < rows; row++) {
            grid.getRowConstraints().add(new RowConstraints());
        }
        for (int index = 0; index < grid.getChildren().size(); index++) {
            Node child = grid.getChildren().get(index);
            GridPane.setRowIndex(child, index / columns);
            GridPane.setColumnIndex(child, index % columns);
            GridPane.setColumnSpan(child, 1);
            GridPane.setHgrow(child, Priority.ALWAYS);
        }
    }

    void updateHeight(BorderPane activeView, double height) {
        if (activeView == null) {
            return;
        }
        if (height < 520 && !activeView.getStyleClass().contains("low-height")) {
            activeView.getStyleClass().add("low-height");
        } else if (height >= 520) {
            activeView.getStyleClass().remove("low-height");
        }
        boolean shortWindow = height < COMPACT_HEIGHT;
        if (shortWindow && !activeView.getStyleClass().contains("short-window")) {
            activeView.getStyleClass().add("short-window");
        } else if (!shortWindow) {
            activeView.getStyleClass().remove("short-window");
        }
    }

    private int columnCount(double width) {
        if (width >= WIDE_LAYOUT) {
            return 3;
        }
        return width >= TWO_COLUMN_LAYOUT ? 2 : 1;
    }

    private void updateDashboardLayout(BorderPane dashboard, int columns) {
        var grid = (GridPane) dashboard.lookup("#dashboard-grid");

        // Cada grupo é {linha, coluna, largura em colunas}.
        // A sequência é a do FXML: indicadores, orçamento, atividade, resumo e ações.
        int[][] cells = switch (columns) {
            case 3 -> new int[][] {
                {0, 0, 1}, {0, 1, 1}, {0, 2, 1}, {1, 0, 2}, {1, 2, 1}, {2, 0, 2}, {2, 2, 1}
            };
            case 2 -> new int[][] {
                {0, 0, 1}, {0, 1, 1}, {1, 0, 2}, {2, 0, 1}, {2, 1, 1}, {3, 0, 2}, {4, 0, 2}
            };
            default -> new int[][] {
                {0, 0, 1}, {1, 0, 1}, {2, 0, 1}, {3, 0, 1}, {4, 0, 1}, {5, 0, 1}, {6, 0, 1}
            };
        };

        grid.getColumnConstraints().clear();
        for (int index = 0; index < columns; index++) {
            var column = new ColumnConstraints();
            column.setPercentWidth(100.0 / columns);
            grid.getColumnConstraints().add(column);
        }

        grid.getRowConstraints().clear();
        int panelRow = cells[3][0];
        for (int row = 0; row <= cells[cells.length - 1][0]; row++) {
            var constraints = new RowConstraints();
            if (row == panelRow && columns > 1) {
                constraints.setVgrow(Priority.ALWAYS);
            }
            grid.getRowConstraints().add(constraints);
        }

        for (int index = 0; index < grid.getChildren().size(); index++) {
            var cell = grid.getChildren().get(index);
            int[] placement = cells[index];
            GridPane.setRowIndex(cell, placement[0]);
            GridPane.setColumnIndex(cell, placement[1]);
            GridPane.setColumnSpan(cell, placement[2]);
        }
    }
}
