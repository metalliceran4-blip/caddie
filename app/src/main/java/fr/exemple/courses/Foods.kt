package fr.exemple.courses

import java.text.Normalizer

class Food(val name: String, val kcal: Int?, val rayon: Int)

object Foods {
    private const val RAW = """
Pomme|52|0
Banane|89|0
Orange|47|0
Citron|29|0
Clémentine|47|0
Fraises|32|0
Raisin|69|0
Poire|57|0
Kiwi|61|0
Ananas|50|0
Pêche|39|0
Cerises|63|0
Mangue|60|0
Melon|34|0
Pastèque|30|0
Framboises|52|0
Avocat|160|0
Abricot|48|0
Myrtilles|57|0
Tomates|18|1
Carottes|41|1
Salade|15|1
Concombre|15|1
Courgette|17|1
Pommes de terre|77|1
Oignons|40|1
Ail|149|1
Poivron|27|1
Brocoli|34|1
Épinards|23|1
Champignons|22|1
Aubergine|25|1
Haricots verts|31|1
Poireau|31|1
Chou-fleur|25|1
Radis|16|1
Maïs|86|1
Petits pois|81|1
Lait|46|2
Beurre|717|2
Yaourt|59|2
Fromage|350|2
Emmental|380|2
Camembert|300|2
Mozzarella|280|2
Crème fraîche|292|2
Oeufs|143|2
Fromage blanc|75|2
Skyr|63|2
Baguette|270|3
Pain de mie|265|3
Croissant|406|3
Pain au chocolat|414|3
Brioche|375|3
Biscottes|400|3
Poulet|165|4
Jambon|110|4
Steak haché|225|4
Saucisses|300|4
Lardons|290|4
Saumon|208|4
Thon|116|4
Boeuf|250|4
Dinde|135|4
Crevettes|99|4
Cabillaud|82|4
Pâtes|355|5
Riz|360|5
Farine|364|5
Sucre|400|5
Huile d'olive|884|5
Sel|0|5
Chocolat|540|5
Céréales|370|5
Confiture|250|5
Miel|304|5
Lentilles|353|5
Biscuits|480|5
Chips|536|5
Pâte à tartiner|539|5
Ketchup|100|5
Mayonnaise|680|5
Moutarde|66|5
Café|-|5
Thé|-|5
Eau|0|6
Jus d'orange|45|6
Soda|42|6
Bière|43|6
Vin|85|6
Papier toilette|-|7
Essuie-tout|-|7
Lessive|-|7
Liquide vaisselle|-|7
Savon|-|7
Dentifrice|-|7
Shampoing|-|7
Éponges|-|7
Sacs poubelle|-|7
"""
    val all: List<Food> = RAW.trim().lines().filter { it.isNotBlank() }.map {
        val p = it.split("|")
        Food(p[0], p[1].toIntOrNull(), p[2].toInt())
    }

    fun norm(s: String): String =
        Normalizer.normalize(s.lowercase().trim(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    fun search(q: String, n: Int = 6): List<Food> {
        val k = norm(q)
        if (k.isEmpty()) return emptyList()
        val starts = all.filter { norm(it.name).startsWith(k) }
        val contains = all.filter { !norm(it.name).startsWith(k) && norm(it.name).contains(k) }
        return (starts + contains).take(n)
    }

    fun find(line: String): Food? {
        val k = norm(line)
        return all.filter { fd ->
            val n = norm(fd.name)
            n.length >= 3 && Regex("(^|[^a-z])" + Regex.escape(n) + "s?($|[^a-z])").containsMatchIn(k)
        }.maxByOrNull { it.name.length }
    }

    fun match(name: String): Food? {
        val k = norm(name)
        return all.firstOrNull { norm(it.name) == k }
            ?: all.firstOrNull { norm(it.name).startsWith(k) && k.length >= 3 }
    }
}
