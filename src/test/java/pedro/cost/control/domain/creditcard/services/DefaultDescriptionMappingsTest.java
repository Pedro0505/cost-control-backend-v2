package pedro.cost.control.domain.creditcard.services;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import pedro.cost.control.domain.creditcard.entities.DescriptionMapping;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DefaultDescriptionMappingsTest {

    private static final DescriptionNormalizer NORMALIZER = DescriptionNormalizer.of(
            IntStream.range(0, DefaultDescriptionMappings.ALL.size())
                    .mapToObj(i -> {
                        DefaultDescriptionMappings.DefaultMapping d = DefaultDescriptionMappings.ALL.get(i);
                        return DescriptionMapping.builder()
                                .id((long) i + 1).position(i + 1)
                                .pattern(d.pattern()).type(d.type()).value(d.value())
                                .build();
                    })
                    .toList()
    );

    // Descrições reais de faturas Nubank
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Ifood *Ifood|Delivery",
            "Ifd*Lm Restaurante e H|Delivery",
            "Ifood *Ifd*Rgb Doces|Delivery",
            "99food *Fast Kebab|Delivery",
            "Ifd*Ifood Club|Assinaturas",
            "Ifood *Clube *Ifood|Assinaturas",
            "Ifd*Raia Drogasil S/A|Saúde",
            "Pag*Oticaboavisao|Saúde",
            "Farmacias Pa*658|Saúde",
            "Dl*Uberrides|Transporte",
            "Uber Uber *Trip Help.U|Transporte",
            "Dl *Uber*Rides|Transporte",
            "Recargapay *Cart. Vem|Transporte",
            "Google Cittamobi|Transporte",
            "Google Youtube|Assinaturas",
            "Google Chess Play And|Assinaturas",
            "Dm*Helpmaxcom|Assinaturas",
            "Mp *Hbomaxassin|Assinaturas",
            "Mp *Melimais|Assinaturas",
            "Mp *Deezer|Assinaturas",
            "Ppro *Microsoft|Assinaturas",
            "Anthropic* Claude Sub|Assinaturas",
            "Vivo Controle|Assinaturas",
            "Recargapay *Vivo28|Assinaturas",
            "Amazonprimebr|Assinaturas",
            "Amazon Ad Free For Pri|Assinaturas",
            "Google Udemy Online C|Educação",
            "Dm*Udemy|Educação",
            "Amazon|Amazon",
            "Amazonmktplc*Clovercom|Amazon",
            "Pag*Steam|Steam",
            "Mercadopago *Ebazarco|Mercado Livre",
            "Mercadolivre*Nanushop|Mercado Livre",
            "Mp *Aliexpress|Compras Online",
            "Casasbahia|Compras Online",
            "Hub*Kabum|Compras Online",
            "Mlp*Magazineluiza|Compras Online",
            "Ebn *Epicgames|Compras Online",
            "Mp *Loteriasonlinexf7|Lazer",
            "Ingresso.Com|Lazer",
            "Fisia Nike Ecommer|Vestuário",
            "Cea Ret 750 Ecpc|Vestuário",
            "Riachuelo129 Pe Recife|Vestuário",
            "Carrefour Center Recif|Mercado",
            "Nestle Brasil Ltda.|Mercado",
            "Pg *Ton Dr Frios|Mercado",
            "Padaria Santo Antonio|Alimentação",
            "Kfc Shopping Tacarun|Alimentação",
            "Glx*Barbearia Japa Org|Cuidados Pessoais",
            "Amazon - Parcela 2/10|Amazon",
            "Loja Desconhecida|Outros"
    })
    void shouldClassifyInvoiceDescriptions(String description, String expected) {
        assertEquals(expected, NORMALIZER.normalize(description));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Pagamento recebido",
            "Estorno de \"Amazon\"",
            "Estorno de \"Dl*Uberrides\" (Uber)",
            "Credito de \"Ebn *Epicgames\""
    })
    void shouldIgnoreNonExpenses(String description) {
        assertNull(NORMALIZER.normalize(description));
    }
}
