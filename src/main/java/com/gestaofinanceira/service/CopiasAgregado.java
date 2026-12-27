package com.gestaofinanceira.service;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.membro.TipoTrabalhador;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.math.BigDecimal;

/**
 * Cria cópias independentes para consulta. Alterar uma cópia não altera os registos do serviço.
 * O AgregadoService decide quem pode consultar os dados privados e regista a origem das cópias.
 */
final class CopiasAgregado {

    private CopiasAgregado() {
    }

    static Agregado copiarAgregado(Agregado original) {
        if (original == null) {
            return null;
        }
        return new Agregado(
                original.getId(),
                original.getNome(),
                original.getDataCriacao(),
                original.isAtivo()
        );
    }

    private static TipoUtilizador copiarTipoUtilizador(TipoUtilizador original) {
        if (original == null) {
            return null;
        }
        if (original.getDesignacao() != null && original.getDescricao() != null) {
            return new TipoUtilizador(
                    original.getId(),
                    original.getDesignacao(),
                    original.getDescricao(),
                    original.isAtivo()
            );
        }
        TipoUtilizador copia = new TipoUtilizador();
        if (original.getId() != null) {
            copia.setId(original.getId());
        }
        if (original.getDesignacao() != null) {
            copia.setDesignacao(original.getDesignacao());
        }
        if (original.getDescricao() != null) {
            copia.setDescricao(original.getDescricao());
        }
        copia.setAtivo(original.isAtivo());
        return copia;
    }

    static Utilizador copiarUtilizador(Utilizador original) {
        if (original == null) {
            return null;
        }
        TipoUtilizador tipoCopia = copiarTipoUtilizador(original.getTipoUtilizador());
        Utilizador copia = new Utilizador();
        if (original.getId() != null) {
            copia.setId(original.getId());
        }
        if (tipoCopia != null) {
            copia.setTipoUtilizador(tipoCopia);
        }
        if (original.getNome() != null) {
            copia.setNome(original.getNome());
        }
        if (original.getEmail() != null) {
            copia.setEmail(original.getEmail());
        }
        copia.setNif(original.getNif());
        // Nunca copiar palavraPasse (hash PBKDF2) para cópias devolvidas pela API pública.
        if (original.getDataRegisto() != null) {
            copia.setDataRegisto(original.getDataRegisto());
        }
        copia.setUltimoLogin(original.getUltimoLogin());
        copia.setTentativasFalhadas(original.getTentativasFalhadas());
        copia.setBloqueado(original.isBloqueado());
        copia.setDataBloqueio(original.getDataBloqueio());
        copia.setAtivo(original.isAtivo());
        return copia;
    }

    static PapelAgregado copiarPapelAgregado(PapelAgregado original) {
        if (original == null) {
            return null;
        }
        return new PapelAgregado(
                original.getId(),
                original.getDesignacao(),
                original.getDescricao()
        );
    }

    static EstadoParticipacao copiarEstadoParticipacao(EstadoParticipacao original) {
        if (original == null) {
            return null;
        }
        if (original.getDesignacao() != null && original.getDescricao() != null) {
            return new EstadoParticipacao(
                    original.getId(),
                    original.getDesignacao(),
                    original.getDescricao()
            );
        }
        EstadoParticipacao copia = new EstadoParticipacao();
        if (original.getId() != null) {
            copia.setId(original.getId());
        }
        if (original.getDesignacao() != null) {
            copia.setDesignacao(original.getDesignacao());
        }
        if (original.getDescricao() != null) {
            copia.setDescricao(original.getDescricao());
        }
        return copia;
    }

    static TipoTrabalhador copiarTipoTrabalhador(TipoTrabalhador original) {
        if (original == null) {
            return null;
        }
        if (original.getDesignacao() != null && original.getDescricao() != null) {
            return new TipoTrabalhador(
                    original.getId(),
                    original.getDesignacao(),
                    original.getDescricao()
            );
        }
        TipoTrabalhador copia = new TipoTrabalhador();
        if (original.getId() != null) {
            copia.setId(original.getId());
        }
        if (original.getDesignacao() != null) {
            copia.setDesignacao(original.getDesignacao());
        }
        if (original.getDescricao() != null) {
            copia.setDescricao(original.getDescricao());
        }
        return copia;
    }

    static EstadoConvite copiarEstadoConvite(EstadoConvite original) {
        if (original == null) {
            return null;
        }
        return new EstadoConvite(
                original.getId(),
                original.getDesignacao(),
                original.getDescricao(),
                original.isAtivo()
        );
    }

    static Convite copiarConvite(Convite original, TipoUtilizador tipoAssociado) {
        if (original == null) {
            return null;
        }
        String designacaoTipo = resolverDesignacaoTipoConvite(tipoAssociado);
        String descricaoTipo = "Tipo de utilizador do convite";
        if (tipoAssociado != null
                && tipoAssociado.getDescricao() != null
                && !tipoAssociado.getDescricao().isBlank()
                && designacaoTipo.equalsIgnoreCase(tipoAssociado.getDesignacao())) {
            descricaoTipo = tipoAssociado.getDescricao();
        }
        TipoUtilizador tipoConvite = new TipoUtilizador(
                original.getTipoUtilizadorId(),
                designacaoTipo,
                descricaoTipo,
                true
        );
        return new Convite(
                original.getId(),
                original.getAgregadoId(),
                tipoConvite,
                copiarEstadoConvite(original.getEstado()),
                original.getEmail(),
                original.getDataEnvio(),
                original.getDataResposta()
        );
    }

    private static String resolverDesignacaoTipoConvite(TipoUtilizador tipoAssociado) {
        if (tipoAssociado != null
                && TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(tipoAssociado.getDesignacao())) {
            return TipoUtilizador.DESIGNACAO_CRIANCA;
        }
        return TipoUtilizador.DESIGNACAO_ADULTO;
    }

    static Membro copiarMembro(Membro original) {
        if (original == null) {
            return null;
        }
        return copiarMembro(original, true);
    }

    static Membro copiarMembro(Membro original, boolean incluirDadosPrivados) {
        Utilizador utilizador = copiarUtilizador(original.getUtilizador());
        Agregado agregado = copiarAgregado(original.getAgregado());
        return construirCopiaMembro(original, utilizador, agregado, incluirDadosPrivados);
    }

    static Membro construirCopiaMembro(Membro original, Utilizador utilizadorCopia,
                                       Agregado agregadoCopia, boolean incluirDadosPrivados) {
        PapelAgregado papelCopia = copiarPapelAgregado(original.getPapelAgregado());
        EstadoParticipacao estadoCopia = copiarEstadoParticipacao(original.getEstadoParticipacao());

        Convite conviteCopia = null;
        TipoTrabalhador tipoTrabalhadorCopia = null;
        BigDecimal rendimentoCopia = null;
        if (incluirDadosPrivados) {
            TipoUtilizador tipoUtilizador = utilizadorCopia == null ? null : utilizadorCopia.getTipoUtilizador();
            conviteCopia = copiarConvite(original.getConvite(), tipoUtilizador);
            tipoTrabalhadorCopia = copiarTipoTrabalhador(original.getTipoTrabalhador());
            rendimentoCopia = original.getRendimentoMensal();
        }

        if (utilizadorCopia != null
                && agregadoCopia != null
                && papelCopia != null
                && estadoCopia != null
                && original.getDataEntrada() != null) {
            return new Membro(
                    original.getId(),
                    utilizadorCopia,
                    agregadoCopia,
                    papelCopia,
                    estadoCopia,
                    conviteCopia,
                    tipoTrabalhadorCopia,
                    rendimentoCopia,
                    original.getDataEntrada(),
                    original.getDataSaida()
            );
        }

        // Alguns registos só têm parte dos dados necessários ao construtor completo.
        Membro copia = new Membro();
        if (original.getId() != null) {
            copia.setId(original.getId());
        }
        if (utilizadorCopia != null) {
            copia.setUtilizador(utilizadorCopia);
        }
        if (agregadoCopia != null) {
            copia.setAgregado(agregadoCopia);
        }
        if (papelCopia != null) {
            copia.setPapelAgregado(papelCopia);
        }
        if (estadoCopia != null) {
            copia.setEstadoParticipacao(estadoCopia);
        }
        if (conviteCopia != null) {
            copia.setConvite(conviteCopia);
        }
        copia.setTipoTrabalhador(tipoTrabalhadorCopia);
        copia.setRendimentoMensal(rendimentoCopia);
        if (original.getDataEntrada() != null) {
            copia.setDataEntrada(original.getDataEntrada());
        }
        if (original.getDataSaida() != null) {
            copia.setDataSaida(original.getDataSaida());
        }
        return copia;
    }
}
