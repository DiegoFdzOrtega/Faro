package com.diegofo.faro.documentos;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FragmentadorTest {

    @Test
    void cadaFragmentoRecuerdaSuSeccion() {
        String md = """
                # Manual

                Introducción general del manual de la empresa con bastante texto para contar.

                ## Uniforme

                La empresa entrega dos uniformes completos al empezar a trabajar en el restaurante.

                ## Fichaje

                El fichaje se hace con la app al entrar y al salir, desde el propio restaurante.
                """;

        List<Fragmento> fragmentos = new Fragmentador().fragmentar(List.of(new Pagina(null, md)));

        assertThat(fragmentos).extracting(Fragmento::seccion).containsExactly("Manual", "Uniforme", "Fichaje");
        assertThat(fragmentos.get(1).texto()).contains("dos uniformes").doesNotContain("fichaje");
    }

    @Test
    void losTextosLargosSePartenSinPasarseDelTamano() {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 60; i++) {
            sb.append("Esta es la frase número ").append(i).append(" de un párrafo enorme sacado de un PDF. ");
        }
        String parrafo = sb.toString();
        List<Fragmento> fragmentos = new Fragmentador(400, 80).fragmentar(List.of(new Pagina(3, parrafo)));

        assertThat(fragmentos).hasSizeGreaterThan(5);
        assertThat(fragmentos).allSatisfy(f -> {
            assertThat(f.texto().length()).isLessThanOrEqualTo(400 + 80 + 100);
            assertThat(f.pagina()).isEqualTo(3);
        });
    }

    @Test
    void ignoraPaginasVaciasYTrozosDemasiadoCortos() {
        List<Fragmento> fragmentos = new Fragmentador().fragmentar(List.of(new Pagina(1, "   "), new Pagina(2, "Hola")));
        assertThat(fragmentos).isEmpty();
    }
}
