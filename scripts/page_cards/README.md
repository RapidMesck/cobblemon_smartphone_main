# Imagens da página do mod

Como criar e atualizar os cards da página do Modrinth e do CurseForge no mesmo estilo.

![Exemplo de card](../../docs/page/social.png)

- `cards.py`: a lista de cards. **É o único arquivo que você precisa editar.**
- `kit.py`: o desenho (bordas, placas, ícones, recorte do celular).
- `captures/`: as capturas do jogo usadas nos cards.
- As imagens prontas saem em `docs/page/`, de onde a página do Modrinth e do CurseForge as carrega.

## Preparar (só na primeira vez)

Precisa de Python 3.9 ou mais novo e do Pillow:

```bash
pip install pillow
```

No Arch e no CachyOS, use `sudo pacman -S python-pillow`.

## Criar um card novo

### 1. Tire a captura

O recorte do celular é automático, mas só funciona se a captura tiver estas medidas:

| Ajuste | Valor |
| --- | --- |
| Janela do jogo | **1600 × 960** (no Prism: Configurações → Minecraft → Tamanho da janela) |
| Escala da interface do Minecraft | **4** |
| Smartphone Settings → Display | **Pixel**, com UI Scale em **100%** |
| Idioma | English (US) |

Antes de apertar **F2**:

- Escolha a cor do card e use o celular **e** o tema dessa cor. Exemplo: `/give @s cobblemon_smartphone:lime_smartphone` e depois Settings → Themes → Lime.
- Deixe conteúdo na tela. App vazio não vende a função.
- Tire o mouse de cima do celular, para não aparecer dica.
- Confira se não aparece nada pessoal: nick, coordenadas da sua base, nome do servidor.
- No calendário, o fuso horário e o nome do mês vêm do seu computador. Para sair em inglês e neutro, use estes argumentos de Java: `-Duser.timezone=UTC -Duser.language=en -Duser.country=US`

Copie o arquivo de `screenshots/` para `scripts/page_cards/captures/` com um nome curto, como `p_structure.png`.

### 2. Escreva o card

Abra o `cards.py` e adicione um item. Há dois tipos.

**App na tela do celular**, em `PHONE_CARDS`:

```python
    "structures": dict(color="lime", title="Structures", icon="structure_compass", capture="p_structure",
                       text="Find villages, ruins and more.",
                       chips=["3D compass", "Distance", "Modded structures"]),
```

Para usar a tela inicial (o celular estreito) em vez de um app, acrescente `home=True`.

**Cena no mundo**, em `SCENE_CARDS`. É igual, com mais dois campos para escolher o pedaço da captura:

```python
    "smartwatch": dict(color="red", title="Smartwatch", icon="watch:red", capture="w_first", corner=(468, 46), zoom=.66,
                       text="Hold a key and a hologram opens over your wrist.",
                       chips=["8 favorites", "16 colors", "Wrist slot", "Controller support"]),
```

- `corner` é o ponto da captura (esquerda, topo) onde o pedaço começa.
- `zoom` diz quanto da captura aparece:

| `zoom` | Pedaço que aparece | Bom para |
| --- | --- | --- |
| `1` | 752 × 528 | Cartões do HUD, Rotom de perto |
| `.66` | 1139 × 800 | Braço com o relógio |
| `.55` | 1367 × 960 | Paisagem |

Para mostrar a captura inteira, como no card do drone, use `corner=(0, 0), zoom=.475, size=(190, 114)`.

O que cada campo aceita:

| Campo | O que colocar |
| --- | --- |
| nome do item | Nome do arquivo, em minúsculas e com hífen: `tm-cloud` |
| `color` | Uma das 16 cores do mod: `white`, `light_gray`, `gray`, `black`, `brown`, `red`, `orange`, `yellow`, `lime`, `green`, `cyan`, `light_blue`, `blue`, `purple`, `magenta`, `pink` |
| `icon` | Ícone de app: o nome de um arquivo de `textures/gui/buttons/glyphs`, sem `.png`. Também vale `bell`, `watch:red` ou um item, como `item:sd_card` |
| `title` | Uma ou duas palavras |
| `text` | Uma frase curta, de até 60 letras |
| `chips` | De 3 a 6 etiquetas de uma a três palavras |

### 3. Gere a imagem

Na pasta do projeto:

```bash
python3 scripts/page_cards/cards.py structures
```

Sem nome, ele gera todas. Para só testar, sem mexer em `docs/page`, use `--out build/page-test`.

Se o título cobrir a imagem ou o texto não couber, aparece um `warning` dizendo o que encurtar.

### 4. Coloque na página

Envie a imagem para o GitHub:

```bash
git add docs/page scripts/page_cards
git commit -m "docs: add structures card"
git push
```

Depois, adicione no texto do Modrinth e do CurseForge, com os tópicos logo abaixo:

```markdown
![Structures: find villages, ruins and more](https://raw.githubusercontent.com/RapidMesck/cobblemon_smartphone_main/master/docs/page/structures.png)

- Pick a structure and follow the 3D compass.
- Structures from other mods are listed too.
```

O texto entre colchetes importa: é o que aparece se a imagem não carregar e o que os leitores de tela leem.

## Atualizar o que já existe

- **Trocar a tela ou a frase de um card:** substitua a captura ou edite o item e gere de novo. O link continua o mesmo; o site pode levar alguns minutos para mostrar a versão nova.
- **Banner "What's new":** edite `NEWS`. Mude a `version` e os três painéis. Cada painel pode ser uma cena (`scene`, `corner`, `zoom`), recortes do HUD (`cuts`, até dois) ou uma lista de apps (`apps`, até três).
- **App novo na grade "All in one phone":** adicione uma linha em `APPS`. A altura se ajusta sozinha.
- **Botão novo:** adicione em `BUTTONS`.

## Regras do estilo

1. **Uma cor por card**, igual à do celular da captura. Evite a mesma cor em dois cards seguidos.
2. **Só capturas reais** da versão atual. Interface mudou, captura nova.
3. **Pouco texto na imagem.** O detalhe vai nos tópicos embaixo, que dá para pesquisar e traduzir.
4. **Tudo em blocos de 4 px**, o tamanho de um pixel do celular. Nada de cantos arredondados lisos, sombra borrada ou captura inclinada.
5. **Uma função por card.** Se precisar de duas frases para explicar, são dois cards.

## Medidas para fazer à mão

Para montar algo no Photoshop, Figma ou Aseprite com a mesma cara. As cores "do tema" estão em `themes/<cor>.json`, nos recursos do mod.

| Parte | Medida |
| --- | --- |
| Card | 1600 × 624, com 24 px transparentes no topo, onde a placa do título sobra para fora |
| Canto em escada | Recuos de 16, 8, 4 e 4 px, um a cada 4 px de altura |
| Borda | Três linhas de 4 px, de fora para dentro: `#141418`; `primary` com 62% de branco; `primary` com 35% de preto |
| Fundo | Listras do papel de parede do tema, com `header_navy` por cima: 86% à esquerda e 30% à direita |
| Placa do título | Em x 40, y 0, com 128 px de altura e fundo `#26262c` |
| Título | Jersey 25, 123 px, cor `#f6ecdc` |
| Frase | Jersey 10, 75 px, branca, em x 52, com 56 px entre linhas |
| Etiquetas | Jersey 10, 56 px, com 60 px de altura |
| Celular | 822 × 806, em x 750, y 52, cortado pela borda de baixo |
| Janela da cena | 752 × 528, em x 812, y 60 |
| Sombra | Dura, 12 px para a direita e para baixo, `#08080e` a 35% |

As fontes estão em `fonts/` e são livres para uso, com a licença em `OFL.txt`.
