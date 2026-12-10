
import com.gestaofinanceira.dao.DatabaseConnection;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;

public class TestarTabelasBD {

    public static void main(String[] args) {

        System.out.println("A consultar tabelas da base de dados...");

        try (Connection ligacao = DatabaseConnection.getConnection()) {

            DatabaseMetaData metaDados = ligacao.getMetaData();

            ResultSet tabelas = metaDados.getTables(
                    ligacao.getCatalog(),
                    null,
                    "%",
                    new String[]{"TABLE"}
            );

            int contador = 0;

            while (tabelas.next()) {
                String nomeTabela = tabelas.getString("TABLE_NAME");

                System.out.println("Tabela encontrada: " + nomeTabela);
                contador++;
            }

            tabelas.close();

            System.out.println("--------------------------------");
            System.out.println("Total de tabelas: " + contador);

        } catch (Exception e) {

            System.out.println("Erro ao consultar as tabelas.");
            e.printStackTrace();
        }
    }
}
