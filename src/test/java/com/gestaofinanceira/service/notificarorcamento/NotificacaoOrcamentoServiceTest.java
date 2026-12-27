package com.gestaofinanceira.service.notificarorcamento;

import com.gestaofinanceira.model.integracao.ConfiguracaoServicoEmail;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.notificacao.TipoNotificacao;
import com.gestaofinanceira.service.NotificacaoService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NotificacaoOrcamentoServiceTest {
    private final TipoNotificacao tipo = new TipoNotificacao("Orcamento", "Teste");
    private final TemplateNotificacao confirmar = modelo(1, "Confirmar");
    private final TemplateNotificacao editar = modelo(2, "Editar");
    private final TemplateNotificacao retirar = modelo(3, "Retirar");

    private TemplateNotificacao modelo(long id, String assunto) {
        return new TemplateNotificacao(id, tipo, assunto, "Teste", true);
    }

    private NotificacaoOrcamentoService preparar(TemplateNotificacao... modelos) {
        return NotificacaoOrcamentoService.comTemplatesGuardados(
                new NotificacaoService(new ConfiguracaoServicoEmail()), List.of(modelos),
                "Confirmar", "Editar", "Retirar");
    }

    @Test
    void selecionaPorAssuntoNaMesmaListaEIgnoraInativos() {
        TemplateNotificacao inativo = modelo(4, "Editar");
        inativo.setAtivo(false);
        assertNotNull(preparar(retirar, inativo, confirmar, editar));
        assertThrows(IllegalStateException.class, () -> preparar(retirar, inativo, confirmar));
    }

    @Test
    void recusaAssuntoAmbiguoOuIdentificadorRepetido() {
        assertThrows(IllegalStateException.class, () -> preparar(confirmar, editar, retirar, modelo(4, "Editar")));
        assertThrows(IllegalArgumentException.class, () -> preparar(confirmar, modelo(1, "Editar"), retirar));
    }
}
