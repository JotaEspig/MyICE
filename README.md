# MyICE

Central multimídia de carro no celular Android (Android 10+, testado para 13+).

## Compilar e instalar

```sh
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk ANDROID_HOME=$HOME/Android/Sdk
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Mapa com trânsito (opcional)
Sem chave, o mapa usa OpenStreetMap, que não tem trânsito. Para usar o Google Maps com a camada de trânsito,
crie uma chave do **Maps SDK for Android** no Google Cloud e adicione ao `local.properties`:

```
MAPS_API_KEY=sua_chave
```

## Primeira execução
Em **Ajustes › Permissões**, libere:

| Permissão | Para quê |
|---|---|
| Acesso a notificações | Controlar a música e ler as curvas do Waze/Maps |
| Sobrepor a outros apps | Dock flutuante |
| Acesso ao uso | O dock saber qual app está na frente |
| Localização | Mapa e clima |
| Acessibilidade (MyICE · tela dividida) | Abrir o Waze/Maps ao lado do MyICE e deixar o dock mais rápido |

No Android 13+, apps instalados fora da Play Store vêm com o acesso a notificações bloqueado ("configuração restrita").
Para liberar, abra Info do app › menu ⋮ › **Permitir configurações restritas** e depois libere o acesso.

## Como funciona
- **Layouts** A (Cockpit), B (Painel) e C (Mosaico), com 4 temas e modo claro, escuro, do sistema ou por horário. Tudo isso fica em Ajustes.
- **Navegação**: o Waze ou o Maps calcula a rota em segundo plano. O MyICE mostra o próprio mapa e a próxima curva,
  lida da notificação do app de navegação. "Abrir no Waze" mostra o app completo, com alertas e rota.
- **Dock flutuante**: aparece ao sair do MyICE e muda conforme o app que está na frente.
  - Com o Waze ou o Maps na frente, mostra Início, os controles de música e Voz. A curva não aparece, porque o próprio app já mostra.
  - Com o Spotify ou outro player na frente, mostra Início, a próxima curva e Voz. A música não aparece.
  - Com qualquer outro app, mostra Início, a curva, a música em versão compacta e Voz.
  - Arraste o dock pela alça. Segure o botão Início para fechar o dock.
- **Tela dividida**: o botão "Waze ao lado" coloca o MyICE e o Waze real lado a lado. Nesse modo o MyICE esconde o próprio mapa
  e mostra só a curva, a música e o relógio. Com o Waze em tela cheia, o dock flutuante tem o botão "Dividir".
- **Sair** (botão vermelho no dock, na barra de status, no dock flutuante e em Ajustes): fecha o MyICE e o dock.
  Se o MyICE for fechado pelos recentes, o dock também some.
- **Abrir ao conectar no carro**: escolha o Bluetooth do carro em Ajustes.

## Protótipos
`prototipos/index.html`
