package com.emed.util;

import javafx.collections.FXCollections;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Optional;

public class SelectionDialogUtil {

    public static <T> T abrirDialogoSelecao(String titulo, List<T> itens, List<TableColumn<T, ?>> colunas) {
        if (itens == null || itens.isEmpty()) return null;
        TableView<T> tabela = new TableView<>();
        tabela.getColumns().addAll(colunas);
        tabela.setItems(FXCollections.observableArrayList(itens));
        tabela.getSelectionModel().selectFirst();

        Dialog<T> dialog = new Dialog<>();
        dialog.setTitle(titulo);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        VBox box = new VBox(8, tabela);
        box.setPadding(new javafx.geometry.Insets(10));
        dialog.getDialogPane().setContent(box);
        dialog.setResultConverter(btn -> btn == ButtonType.OK ? tabela.getSelectionModel().getSelectedItem() : null);
        Optional<T> res = dialog.showAndWait();
        return res.orElse(null);
    }
}
