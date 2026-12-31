package com.myice.embed;

import android.view.MotionEvent;
import android.view.Surface;

/**
 * Serviço que roda como usuário shell (via Shizuku) e hospeda apps em telas virtuais.
 * Cada [key] ("nav", "music"...) tem a sua própria tela virtual.
 */
interface IEmbedService {
    /** Exigido pelo Shizuku para encerrar o UserService. */
    void destroy() = 16777114;

    /** Cria (ou reaproveita) a tela virtual [key] desenhando em [surface]. Retorna o displayId. */
    int createDisplay(String key, in Surface surface, int width, int height, int dpi) = 1;

    /** Troca/remove a superfície (null = quadro fora da tela; o app continua rodando). */
    void setSurface(String key, in Surface surface, int width, int height, int dpi) = 2;

    /** Abre o componente (pacote/atividade) na tela virtual. Retorna a saída do comando. */
    String launch(String component, int displayId) = 3;

    /** Abre uma URI (ex.: rota do Waze) num app, na tela virtual. */
    String startUri(String uri, String pkg, int displayId) = 4;

    oneway void injectMotion(in MotionEvent event, int displayId) = 5;

    oneway void injectKey(int keyCode, int displayId) = 6;

    /** Destrói todas as telas virtuais (os apps nelas são fechados). */
    void release() = 7;
}
