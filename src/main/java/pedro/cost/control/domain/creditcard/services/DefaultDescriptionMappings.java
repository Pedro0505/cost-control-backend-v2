package pedro.cost.control.domain.creditcard.services;

import pedro.cost.control.domain.creditcard.emuns.DescriptionMappingType;

import java.util.List;

import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.ALIMENTACAO;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.AMAZON;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.ASSINATURAS;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.COMPRAS_ONLINE;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.CUIDADOS_PESSOAIS;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.DELIVERY;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.EDUCACAO;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.LAZER;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.MERCADO;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.MERCADOLIVRE;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.SAUDE;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.STEAM;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.TRANSPORTE;
import static pedro.cost.control.domain.creditcard.emuns.DescriptionNameEnum.VESTUARIO;


final class DefaultDescriptionMappings {

    record DefaultMapping(String pattern, DescriptionMappingType type, String value) {
        static DefaultMapping ignore(String pattern) {
            return new DefaultMapping(pattern, DescriptionMappingType.IGNORE, null);
        }

        static DefaultMapping classify(String pattern, String value) {
            return new DefaultMapping(pattern, DescriptionMappingType.CLASSIFY, value);
        }
    }

    static final List<DefaultMapping> ALL = List.of(
            DefaultMapping.ignore("(?i)\\bpagamento(s)?\\s*recebido\\b"),
            DefaultMapping.ignore("(?i)\\bestorno\\b"),
            DefaultMapping.ignore("(?i)^credito\\s+de\\b"),

            DefaultMapping.classify(
                    "(?i)farmaci|pague\\s*menos|raia\\s*drogasil|drogasil|pharma|fcia|imifarma|otica",
                    SAUDE.getValue()
            ),

            DefaultMapping.classify("(?i)amazon\\s*prime|prime\\s*aluguel|amazon\\s+ad\\s+free", ASSINATURAS.getValue()),
            DefaultMapping.classify("(?i)ifood\\s*\\*?\\s*club", ASSINATURAS.getValue()),
            DefaultMapping.classify("(?i)melimais|hbomax|helpmax|crunchyroll|deezer|anthropic|claude", ASSINATURAS.getValue()),
            DefaultMapping.classify("(?i)match\\s*fit", ASSINATURAS.getValue()),
            DefaultMapping.classify("(?i)\\bvivo|recvivo", ASSINATURAS.getValue()),
            DefaultMapping.classify("(?i)microsoft", ASSINATURAS.getValue()),
            DefaultMapping.classify("(?i)ebanx|xsolla", ASSINATURAS.getValue()),

            DefaultMapping.classify("(?i)udemy|alura|coursera", EDUCACAO.getValue()),

            DefaultMapping.classify("(?i)\\buber|uberrides|99app|\\b99\\s+ride", TRANSPORTE.getValue()),
            DefaultMapping.classify("(?i)cittamobi|cart\\.?\\s*vem\\b|cartvem", TRANSPORTE.getValue()),

            DefaultMapping.classify("(?i)google", ASSINATURAS.getValue()),

            DefaultMapping.classify("(?i)^ifd\\s*\\*|ifood|99food|livup", DELIVERY.getValue()),

            DefaultMapping.classify("(?i)amazon", AMAZON.getValue()),
            DefaultMapping.classify("(?i)steam", STEAM.getValue()),
            DefaultMapping.classify(
                    "(?i)aliexpress|shopee|magazineluiza|magalu|magazinelu|casas\\s*bahia|kabum",
                    COMPRAS_ONLINE.getValue()
            ),
            DefaultMapping.classify("(?i)ferreira\\s*costa|nuuvem|epicgames|blizzard", COMPRAS_ONLINE.getValue()),
            DefaultMapping.classify("(?i)loterias", LAZER.getValue()),
            DefaultMapping.classify("(?i)mercadolivre|mercadopago|^mp\\b|^mlp\\b", MERCADOLIVRE.getValue()),

            DefaultMapping.classify(
                    "(?i)nike|centauro|riachuelo|^cea\\b|renner|\\bmoda\\b|sonho\\s+dos\\s+pes",
                    VESTUARIO.getValue()
            ),

            DefaultMapping.classify(
                    "(?i)supermercado|carrefour|atacadao|nestle|frios|diretodaorta|hortifruti|maralco",
                    MERCADO.getValue()
            ),

            DefaultMapping.classify(
                    "(?i)padaria|kfc|burger|pizza|\\bcafe\\b|cacau\\s*show|milk\\s*moo|sao\\s*braz",
                    ALIMENTACAO.getValue()
            ),

            DefaultMapping.classify("(?i)barbearia|cosmetic|beleza", CUIDADOS_PESSOAIS.getValue()),

            DefaultMapping.classify("(?i)ingresso|airbnb|pousada|hotel|cinema", LAZER.getValue())
    );

    private DefaultDescriptionMappings() {
    }
}
