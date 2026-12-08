package com.philco.dynbar.ui;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * [BUG O-02] As miniaturas dos papeis sao preenchidas por uma thread daemon
 * ({@code loadWallThumbs}) e lidas na thread da UI ({@code drawWalls}). Sem
 * {@code volatile}, a thread da UI pode nao enxergar a escrita do worker e
 * redesenhar com o array antigo (ou com {@code wallThumbsLoading} ainda true,
 * abortando o carregamento).
 *
 * <p>A visibilidade entre threads nao tem efeito observavel em um teste de host
 * sem duas threads reais (seria flaky). O que este teste fixa e o contrato
 * declarado: os campos compartilhados precisam ser {@code volatile}.
 */
public class OverlaysThreadingTest {

    @Test public void wallThumbsEVolatile() throws Exception {
        assertTrue("wallThumbs e escrito pelo worker de thumbs: precisa ser volatile",
                isVolatile("wallThumbs"));
    }

    @Test public void wallThumbsLoadingEVolatile() throws Exception {
        assertTrue("wallThumbsLoading e escrito pelo worker de thumbs: precisa ser volatile",
                isVolatile("wallThumbsLoading"));
    }

    private static boolean isVolatile(String name) throws Exception {
        Field field = Overlays.class.getDeclaredField(name);
        return Modifier.isVolatile(field.getModifiers());
    }
}
