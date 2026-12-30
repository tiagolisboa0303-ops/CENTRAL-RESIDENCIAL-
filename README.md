# Central Residencial — 0.1.0 (diagnóstico)

Aplicativo nativo Android 9+ para uso em meia tela, ao lado do Hik-Connect. Esta primeira versão não envia comandos de segurança.

## Teste no Galaxy Tab A
1. Instale o APK de debug criado em Actions. Não substitui a Central Fusion.
2. Abra o Hik-Connect (sessão existente) e use a tela dividida com Central Residencial.
3. Na central, toque em Conectar. Entre **no portal AUXSOL diretamente no tablet**, abra sua usina e toque em Painel. A leitura experimental extrai somente os números exibidos do site oficial; uma mudança de layout pode interrompê-la. Nenhuma senha é coletada, enviada ou salva no código. O WebView mantém apenas a sessão local. O painel tenta reler a cada 15 s e recarrega o portal a cada 5 min. Horário de leitura e idade fornecida pela fonte são distintos.
4. Abra Spotify, inicie reprodução, conceda acesso a notificações somente se desejar permitir controles de mídia. O aplicativo consulta apenas a sessão de mídia Spotify.
5. Alarme e SOS: ainda não integrados. O interruptor cinza mostra estado desconhecido, **não confirma desarme**. Nenhum toque envia comandos ao alarme. O aplicativo oficial pode ser aberto manualmente.
6. Clima Open-Meteo usa coordenadas aproximadas da cidade de Anápolis e atualiza a cada 15 minutos.

## Compilação
GitHub Actions: workflow Compilar APK Central Residencial, Gradle 8.7, Android SDK 34, Java 17. Artefato CentralResidencial-v0.1.0. É uma versão de testes, não validada fisicamente antes da instalação. O APK debug será adequado ao teste inicial, não à distribuição pública.

## Próximas etapas
- Teste de persistência do modo dividido e leitura solar no WebView Android 9 (incluindo reconexão).
- Integração oficial/validada do Smart Líder com quatro ações separadas: armar, desarmar, ligar e desligar sirene; autenticação para desarmar, estados reais e confirmação para SOS.
- Automatizar abertura na inicialização somente após validar estabilidade; não foi implementado nesta versão.
- Refinar interface compacta conforme foto no tablet.
