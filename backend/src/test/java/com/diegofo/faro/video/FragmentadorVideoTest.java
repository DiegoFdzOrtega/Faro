package com.diegofo.faro.video;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FragmentadorVideoTest {

    private static List<Segmento> frases(int cuantas, int largo, double duracion) {
        List<Segmento> s = new ArrayList<>();
        for (int i = 0; i < cuantas; i++) {
            s.add(new Segmento(i * duracion, i * duracion + duracion - 0.5, ("f" + i + " ").repeat(largo / 3).strip()));
        }
        return s;
    }

    @Test
    void videoCortoEsUnSoloFragmentoConSuTramo() {
        var r = new FragmentadorVideo().fragmentar(List.of(
                new Segmento(0, 3.2, "Hola equipo."),
                new Segmento(3.4, 7, "Hoy vemos el protocolo de alérgenos.")));
        assertEquals(1, r.size());
        assertEquals("Hola equipo. Hoy vemos el protocolo de alérgenos.", r.get(0).texto());
        assertEquals(0, r.get(0).inicio());
        assertEquals(7, r.get(0).fin());
    }

    @Test
    void ningunFragmentoPasaDelTamanoYNoSeCortanFrases() {
        var entrada = frases(40, 120, 5);
        var r = new FragmentadorVideo(400, 8).fragmentar(entrada);
        assertTrue(r.size() > 5);
        for (var f : r) {
            assertTrue(f.texto().length() <= 400, f.texto().length() + " caracteres");
            assertTrue(f.fin() > f.inicio());
        }
        // Todas las frases aparecen en algún fragmento
        for (var s : entrada) {
            assertTrue(r.stream().anyMatch(f -> f.texto().contains(s.texto())));
        }
    }

    @Test
    void cadaFragmentoRepiteLaUltimaFraseDelAnterior() {
        var r = new FragmentadorVideo(400, 8).fragmentar(frases(20, 120, 5));
        for (int i = 1; i < r.size(); i++) {
            String anterior = r.get(i - 1).texto();
            String ultimaFrase = anterior.substring(anterior.lastIndexOf("f"));
            assertTrue(r.get(i).texto().contains(ultimaFrase.split(" ")[0]));
            assertTrue(r.get(i).inicio() < r.get(i - 1).fin());
        }
    }

    @Test
    void unSilencioLargoEmpiezaFragmentoNuevoSinSolapar() {
        var r = new FragmentadorVideo().fragmentar(List.of(
                new Segmento(0, 4, "Primera parte."),
                new Segmento(30, 34, "Segunda parte, tras una pausa.")));
        assertEquals(2, r.size());
        assertEquals("Primera parte.", r.get(0).texto());
        assertEquals("Segunda parte, tras una pausa.", r.get(1).texto());
        assertEquals(30, r.get(1).inicio());
    }

    @Test
    void ignoraFrasesVaciasYListaVacia() {
        assertTrue(new FragmentadorVideo().fragmentar(List.of()).isEmpty());
        assertTrue(new FragmentadorVideo().fragmentar(List.of(new Segmento(0, 1, "  "))).isEmpty());
    }

    @Test
    void formateaTiempos() {
        assertEquals("0:00", Tiempo.formato(0));
        assertEquals("0:07", Tiempo.formato(7.9));
        assertEquals("12:34", Tiempo.formato(754.2));
        assertEquals("1:02:05", Tiempo.formato(3725));
    }
}
