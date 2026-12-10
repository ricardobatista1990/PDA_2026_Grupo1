import com.gestaofinanceira.dao.DatabaseConnection;

import java.sql.Connection;
import java.sql.DatabaseMetaData;

public class TestarLigacaoBD {

    public static void main(String[] args) {

        System.out.println("A tentar ligar à base de dados...");

        try (Connection ligacao = DatabaseConnection.getConnection()) {

            System.out.println("Ligação estabelecida com sucesso!");

            DatabaseMetaData metaDados = ligacao.getMetaData();

            System.out.println("Servidor: "
                    + metaDados.getURL());

            System.out.println("Base de dados: "
                    + ligacao.getCatalog());

            System.out.println("Versão MySQL: "
                    + metaDados.getDatabaseProductVersion());

        } catch (Exception e) {

            System.out.println("Não foi possível estabelecer a ligação.");
            e.printStackTrace();

        }
    }
}