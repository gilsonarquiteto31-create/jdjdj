package com.example.data.catalog

import com.example.data.model.AppCategory
import com.example.data.model.WebAppEntity
import com.example.data.security.UrlValidator

data class CatalogEntry(
    val name: String,
    val url: String,
    val category: AppCategory,
    val accentColorHex: Long,
    val description: String,
    val starter: Boolean = false
) {
    val domain: String get() = UrlValidator.extractDomain(url)

    fun toEntity(): WebAppEntity = WebAppEntity(
        name = name,
        url = url,
        domain = domain,
        category = category.name,
        accentColorHex = accentColorHex,
        isPinned = starter && (name == "YouTube" || name == "Instagram" || name == "Telegram" || name == "Gmail"),
        description = description
    )
}

object WebAppCatalog {
    val allEntries: List<CatalogEntry> = listOf(
        // Mídia
        CatalogEntry("YouTube", "https://m.youtube.com", AppCategory.VIDEO, 0xFFFF0000, "Vídeos, canais e música sem instalar o app", starter = true),
        CatalogEntry("Spotify", "https://open.spotify.com", AppCategory.VIDEO, 0xFF1DB954, "Player web para playlists e podcasts", starter = true),
        CatalogEntry("Twitch", "https://m.twitch.tv", AppCategory.VIDEO, 0xFF9146FF, "Transmissões ao vivo e criadores"),
        CatalogEntry("Vimeo", "https://vimeo.com", AppCategory.VIDEO, 0xFF1AB7EA, "Vídeos em alta definição e portfólios"),

        // Social
        CatalogEntry("Instagram", "https://www.instagram.com", AppCategory.SOCIAL, 0xFFE1306C, "Feed, stories e mensagens diretas", starter = true),
        CatalogEntry("Telegram", "https://web.telegram.org", AppCategory.SOCIAL, 0xFF0088CC, "Conversas rápidas na nuvem", starter = true),
        CatalogEntry("X", "https://x.com", AppCategory.SOCIAL, 0xFF111827, "Notícias em tempo real e debates"),
        CatalogEntry("Reddit", "https://www.reddit.com", AppCategory.SOCIAL, 0xFFFF4500, "Comunidades e discussões sobre tudo"),
        CatalogEntry("LinkedIn", "https://www.linkedin.com", AppCategory.SOCIAL, 0xFF0A66C2, "Rede profissional e vagas"),
        CatalogEntry("Pinterest", "https://br.pinterest.com", AppCategory.SOCIAL, 0xFFE60023, "Ideias visuais e referências"),

        // Trabalho
        CatalogEntry("Gmail", "https://mail.google.com", AppCategory.WORK, 0xFFEA4335, "Seu e-mail direto no container", starter = true),
        CatalogEntry("Notion", "https://www.notion.so", AppCategory.WORK, 0xFF191919, "Notas, tarefas e projetos organizados", starter = true),
        CatalogEntry("Trello", "https://trello.com", AppCategory.WORK, 0xFF0052CC, "Quadros Kanban para equipes e metas"),
        CatalogEntry("Canva", "https://www.canva.com", AppCategory.WORK, 0xFF00C4CC, "Design rápido para posts e apresentações"),
        CatalogEntry("Google Drive", "https://drive.google.com", AppCategory.WORK, 0xFF4285F4, "Acesse seus arquivos na nuvem"),
        CatalogEntry("Figma", "https://www.figma.com", AppCategory.WORK, 0xFFA259FF, "Visualização e revisão de interfaces"),

        // Notícias
        CatalogEntry("G1", "https://g1.globo.com", AppCategory.NEWS, 0xFFC4170C, "Notícias do Brasil e do mundo", starter = true),
        CatalogEntry("BBC News", "https://www.bbc.com/portuguese", AppCategory.NEWS, 0xFFBB1919, "Reportagens e análises internacionais"),
        CatalogEntry("Wikipedia", "https://pt.m.wikipedia.org", AppCategory.NEWS, 0xFF3366CC, "Enciclopédia livre em português", starter = true),
        CatalogEntry("TecMundo", "https://www.tecmundo.com.br", AppCategory.NEWS, 0xFF0078D4, "Tecnologia, celulares e ciência"),

        // Compras
        CatalogEntry("Mercado Livre", "https://www.mercadolivre.com.br", AppCategory.SHOPPING, 0xFFE6C200, "Compras e acompanhamento de entregas", starter = true),
        CatalogEntry("Amazon", "https://www.amazon.com.br", AppCategory.SHOPPING, 0xFFFF9900, "Loja online e ofertas diárias"),
        CatalogEntry("Shopee", "https://shopee.com.br", AppCategory.SHOPPING, 0xFFEE4D2D, "Produtos, cupons e pedidos"),
        CatalogEntry("OLX", "https://www.olx.com.br", AppCategory.SHOPPING, 0xFF6E0AD6, "Classificados e desapegos locais"),

        // Finanças
        CatalogEntry("TradingView", "https://br.tradingview.com", AppCategory.FINANCE, 0xFF2962FF, "Gráficos de ações, câmbio e cripto"),
        CatalogEntry("Yahoo Finanças", "https://br.financas.yahoo.com", AppCategory.FINANCE, 0xFF6001D2, "Cotações, notícias e carteiras"),
        CatalogEntry("Investing", "https://br.investing.com", AppCategory.FINANCE, 0xFF1B5E20, "Mercados globais e calendário econômico"),

        // Ferramentas
        CatalogEntry("Google Maps", "https://maps.google.com", AppCategory.TOOLS, 0xFF34A853, "Mapas, rotas e estabelecimentos", starter = true),
        CatalogEntry("Tradutor", "https://translate.google.com", AppCategory.TOOLS, 0xFF4285F4, "Tradução rápida de textos e sites"),
        CatalogEntry("Excalidraw", "https://excalidraw.com", AppCategory.TOOLS, 0xFF6965DB, "Quadro branco colaborativo para rascunhos"),
        CatalogEntry("Photopea", "https://www.photopea.com", AppCategory.TOOLS, 0xFF18A497, "Editor de imagens completo no navegador"),
        CatalogEntry("Fast Speed", "https://fast.com/pt/", AppCategory.TOOLS, 0xFFE50914, "Teste rápido de velocidade da internet"),

        // Jogos
        CatalogEntry("Chess.com", "https://www.chess.com", AppCategory.GAMES, 0xFF7FA650, "Xadrez online e quebra-cabeças"),
        CatalogEntry("Lichess", "https://lichess.org", AppCategory.GAMES, 0xFF3B82F6, "Xadrez gratuito, rápido e leve"),
        CatalogEntry("2048", "https://play2048.co", AppCategory.GAMES, 0xFFEDC22E, "Clássico desafio de números"),
        CatalogEntry("Poki", "https://poki.com/br", AppCategory.GAMES, 0xFF00C2FF, "Jogos instantâneos direto na web")
    )

    val starterEntries: List<CatalogEntry>
        get() = allEntries.filter { it.starter }
}
