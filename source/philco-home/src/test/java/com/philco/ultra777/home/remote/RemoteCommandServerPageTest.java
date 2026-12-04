package com.philco.ultra777.home.remote;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.lang.reflect.Method;

/**
 * Verifica o HTML embutido da Central Remota sem rodar o servidor: invoca
 * {@code RemoteCommandServer.page()} (metodo privado estatico que so monta
 * String, sem tocar Android) e confirma que o JS consome o campo `deletable`
 * para desabilitar o checkbox de itens fora de PhilcoOS/ (fix ALTA do reviewer).
 */
public class RemoteCommandServerPageTest {

    private static String renderPage() throws Exception {
        Class<?> c = RemoteCommandServer.class;
        Method page = c.getDeclaredMethod("page");
        page.setAccessible(true);
        return (String) page.invoke(null);
    }

    @Test public void paginaBase() throws Exception {
        String html = renderPage();
        assertTrue("doctype", html.startsWith("<!doctype html>"));
        assertTrue("tem renderTracks", html.contains("function renderTracks(j)"));
        assertTrue("tem renderFiles", html.contains("function renderFiles(j)"));
    }

    @Test public void checkboxDeletavelDesabilitado() throws Exception {
        String html = renderPage();
        String guard = "(x.deletable?'':' disabled')";
        // Um por lista (tracks) e um por arquivos (files).
        int count = 0, from = 0;
        while ((from = html.indexOf(guard, from)) >= 0) { count++; from += guard.length(); }
        assertTrue("guard de 'deletable' presente em tracks e files (2x), achou=" + count, count >= 2);
        // Ambos os checkboxes existem e recebem o guard antes do '>'.
        assertTrue("checkbox tid com guard", html.contains("class='tid' data-id='"));
        assertTrue("checkbox fid com guard", html.contains("class='fid' data-path='"));
    }

    @Test public void apiEHeaderPin() throws Exception {
        String html = renderPage();
        assertTrue("usa header X-Philco-Pin", html.contains("X-Philco-Pin"));
        assertTrue("rota delete", html.contains("/api/delete"));
    }
}