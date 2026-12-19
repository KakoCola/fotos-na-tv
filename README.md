# Fotos na TV

Mostra as fotos do celular na TV. O celular é o controle (a tela com a foto,
as informações e as miniaturas); a TV, com um Fire TV Stick, mostra só a foto
escolhida, em tela cheia.

São dois apps:

| App | Instala em | Arquivo |
| --- | --- | --- |
| Fotos na TV (controle) | Celular Android 8 ou mais novo | `FotosNaTV-celular.apk` |
| Fotos na TV (receptor) | Fire TV Stick (Fire OS 5 ou mais novo) | `FotosNaTV-tv.apk` |

Os dois precisam estar **no mesmo Wi-Fi**. Nenhuma foto fica guardada na TV.

## Onde baixar os instaladores

O GitHub gera os dois APKs sozinho a cada mudança no código:

- Versão oficial (branch `main`): página **Releases** do repositório, sempre
  com os mesmos nomes de arquivo:
  - `https://github.com/kakocola/fotos-na-tv/releases/latest/download/FotosNaTV-celular.apk`
  - `https://github.com/kakocola/fotos-na-tv/releases/latest/download/FotosNaTV-tv.apk`
- Versões de teste (outras branches): aba **Actions** → execução mais recente →
  **Artifacts** (vem um .zip com os dois APKs).

Todas as versões são assinadas com a mesma chave (`keystore/`), então uma
versão nova instala por cima da anterior, sem desinstalar.

## Instalar no Fire TV Stick

1. No Fire TV, abra a loja (lupa) e instale o app gratuito **Downloader**.
2. Vá em **Configurações → Minha Fire TV → Opções do desenvolvedor →
   Instalar apps desconhecidos** e ligue para o **Downloader**.
   (Se "Opções do desenvolvedor" não aparecer: **Minha Fire TV → Sobre**,
   clique 7 vezes em cima do nome do aparelho.)
3. Abra o Downloader, digite o endereço do `FotosNaTV-tv.apk` (acima) e
   clique em **Go**. Quando terminar o download, clique em **Instalar**.
4. Abra **Fotos na TV**. A tela mostra o nome da TV e um código de 4 dígitos.

## Instalar no celular

1. No celular, abra o link do `FotosNaTV-celular.apk` e baixe.
2. Toque no arquivo baixado. Na primeira vez o Android pede para permitir
   "instalar apps desta fonte": permita e volte.
3. Abra **Fotos na TV** e permita o acesso às fotos.
4. Toque no ícone de transmitir (canto de baixo, à direita) e escolha a TV.
   Se ela não aparecer, digite o código de 4 dígitos que está na tela da TV.
5. No mesmo quadro, toque em **Liberar bateria do app**, para a apresentação
   não parar quando a tela do celular apagar (MIUI/Xiaomi fecha apps).

## Como usar

- **Local das fotos**: escolhe a pasta (Câmera, WhatsApp, Downloads...).
- **Deslizar** a foto para os lados ou a fita de miniaturas para cima/baixo
  troca de foto; tocar numa miniatura vai direto para ela.
- **Play/Pause**: apresentação automática; o botão do relógio troca o tempo
  de cada foto (3, 5, 10 ou 15 segundos).
- **Stop**: volta para a primeira foto e deixa a TV em espera.
- **Controle remoto do Fire TV**: setas esquerda/direita trocam a foto e o
  botão do meio (ou play/pause) inicia e pausa a apresentação.
- Botão verde: abre o Spotify, que toca a música em paralelo.
- Segure o dedo em qualquer botão para ver o que ele faz.

## Estrutura do código

| Pasta | O que tem |
| --- | --- |
| `comum/` | O "idioma" que celular e TV falam (protocolo da conexão). |
| `celular/` | App do celular, em Kotlin com Jetpack Compose (Android 8+). |
| `tv/` | App do Fire TV, em Kotlin com Views clássicas, sem bibliotecas extras (Android 5.1+). |

Como funciona por trás: a TV anuncia o serviço `_fotosnatv._tcp` na rede
(NSD/mDNS) e espera conexão na porta 47800. O celular se conecta, redimensiona
cada foto para o tamanho da tela da TV (até 1920×1080, JPEG) e envia a foto
atual, a próxima e a anterior. A TV guarda no máximo 4 fotos na memória.

Para compilar no computador: `./gradlew assembleRelease` (precisa do Android SDK).
