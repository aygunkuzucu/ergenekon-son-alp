package com.example.ergenekon.renderer

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Procedural pixel-art sprite atlas compiled once into crisp ImageBitmaps.
 * Drawn with FilterQuality.None for razor-sharp authentic 16-bit pixel art.
 */
class PixelSpriteAtlas {

    val alpIdle: ImageBitmap
    val alpWalkA: ImageBitmap
    val alpWalkB: ImageBitmap
    val alpFlash: ImageBitmap

    val karaburaA: ImageBitmap
    val karaburaB: ImageBitmap
    val alkarisiA: ImageBitmap
    val alkarisiB: ImageBitmap
    val gulyabaniA: ImageBitmap
    val gulyabaniB: ImageBitmap

    val demirKurtA: ImageBitmap
    val demirKurtB: ImageBitmap
    val demirKurtFlash: ImageBitmap

    val gemTurquoise: ImageBitmap
    val gemGold: ImageBitmap
    val gemRadiant: ImageBitmap

    val brazierA: ImageBitmap
    val brazierB: ImageBitmap
    val obelisk: ImageBitmap

    val gokBlade: ImageBitmap
    val tengriBlade: ImageBitmap
    val fireArrow: ImageBitmap
    val flameArrow: ImageBitmap
    val ironAxe: ImageBitmap
    val mountainAxe: ImageBitmap
    val treasureChest: ImageBitmap

    init {
        val alpPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF0A0F18.toInt(), // deep outline
            'H' to 0xFFD99B43.toInt(), // gold helmet highlight
            'B' to 0xFFA46B2A.toInt(), // hammered bronze
            'D' to 0xFF6B421A.toInt(), // dark bronze
            'C' to 0xFF9F1239.toInt(), // crimson cloak
            'R' to 0xFF5C0D24.toInt(), // deep cloak shadow
            'S' to 0xFFD4A373.toInt(), // warm skin
            'T' to 0xFF22D3EE.toInt(), // glowing turquoise
            'L' to 0xFF8EF4FF.toInt(), // bright blade edge
            'A' to 0xFF334155.toInt(), // dark slate boots/mail
        )

        val alpFrameA = arrayOf(
            "......CCC.......",
            ".....CKHHK......",
            "......KHHK......",
            ".....KBHHBK.....",
            "....KBBBBBBK....",
            "....KBKSSKBK....",
            "...RCKBTTBKCL...",
            "..RRCKBBBBKCTL..",
            "..RCKBDBDBKCTL..",
            ".RRCKBBHHBBKCT..",
            ".RCKBBBBBBBBKT..",
            ".RCKDDBBBBDKK...",
            "..RK.KAAKAAK....",
            ".....KAAKAAK....",
            ".....KBBK.KK....",
            ".....KKKK.......",
        )

        val alpFrameB = arrayOf(
            "......CCC.......",
            ".....CKHHK......",
            "......KHHK......",
            ".....KBHHBK.....",
            "....KBBBBBBK....",
            "....KBKSSKBK....",
            "..RRCKBTTBKCL...",
            ".RRC.KBBBBKCTL..",
            ".RC.KBDBDBKCTL..",
            "RRC.KBBHHBBKCT..",
            "RC..KBBBBBBKT...",
            ".R..KDDBBBDKK...",
            "....KAAKKAAK....",
            "....KAAK.KAAK...",
            "....KKKK..KBK...",
            "..........KKK...",
        )

        val alpFrameC = arrayOf(
            "......CCC.......",
            ".....CKHHK......",
            "......KHHK......",
            ".....KBHHBK.....",
            "....KBBBBBBK....",
            "....KBKSSKBK....",
            "...RCKBTTBKCL...",
            "..RRCKBBBBKCTL..",
            "..RCKBDBDBKCTL..",
            ".RRCKBBHHBBKCT..",
            ".RCKBBBBBBBBKT..",
            ".RCKDDBBBBDKK...",
            "...K.KAAKAAK....",
            "....KAAK.KAAK...",
            "....KBBK..KKK...",
            "....KKKK........",
        )

        alpIdle = buildBitmap(alpFrameA, alpPalette)
        alpWalkA = buildBitmap(alpFrameB, alpPalette)
        alpWalkB = buildBitmap(alpFrameC, alpPalette)
        alpFlash = buildSolidSilhouette(alpFrameA, 0xFFFFE4E6.toInt())

        // Karabura (Shadow Hound)
        val houndPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF05080F.toInt(),
            'D' to 0xFF172033.toInt(),
            'M' to 0xFF2B3952.toInt(),
            'E' to 0xFFFF2E63.toInt(), // crimson eyes
            'W' to 0xFFE2E8F0.toInt(), // fangs
        )
        val houndA = arrayOf(
            "..........KK..",
            "....K.K..KMK..",
            "...KMKK.KMMMK.",
            "..KMMMMKMMMEMK",
            ".KMMMMMDMMMMKK",
            "KMDMMMMMDMMWWK",
            "KDDMMMMDDMMKK.",
            ".KKDDDDDDDK...",
            ".KDK.KDDKDK...",
            "KDK..KDK.KDK..",
            "KK...KK..KK...",
        )
        val houndB = arrayOf(
            "..........KK..",
            "...K..K..KMK..",
            "..KMKK..KMMMK.",
            ".KMMMMKKMMMEMK",
            "KMMMMMMDMMMMKK",
            "KMDMMMMMDMMWWK",
            ".KKDDDDDDMMKK.",
            "..KDDDDDDDK...",
            "..KDK..KDK....",
            "...KDK..KDK...",
            "...KK...KK....",
        )
        karaburaA = buildBitmap(houndA, houndPalette)
        karaburaB = buildBitmap(houndB, houndPalette)

        // Alkarisi (Steppe Turquoise Wraith)
        val wraithPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF06131D.toInt(),
            'S' to 0xFF0F3B4C.toInt(), // deep teal shroud
            'M' to 0xFF155E75.toInt(), // mid teal
            'T' to 0xFF22D3EE.toInt(), // glowing turquoise
            'L' to 0xFFA5F3FC.toInt(),
            'B' to 0xFFB47B38.toInt(), // bronze mask fragment
        )
        val wraithA = arrayOf(
            "....KKKKK.....",
            "...KSSSSSK....",
            "..KSMMBMMSK...",
            "..KMBTBTBMK...",
            "..KSMBLBMSK...",
            ".KSMMMMMMMSK..",
            ".KSMTMKMTMSK..",
            "KSSMMMMMMMSSK.",
            "KSSMMSSMMMSSK.",
            ".KSSKSSKSSSK..",
            "..KS.KS..KS...",
            "......K.......",
        )
        val wraithB = arrayOf(
            "....KKKKK.....",
            "...KSSSSSK....",
            "..KSMMBMMSK...",
            "..KMBTBTBMK...",
            "..KSMBLBMSK...",
            ".KSMMMMMMMSK..",
            "KSSMTMKMTMSSK.",
            "KSSMMMMMMMSSK.",
            ".KSSSMSSMSSK..",
            "..KS.KS..KS...",
            "..K..K....K...",
            "..............",
        )
        alkarisiA = buildBitmap(wraithA, wraithPalette)
        alkarisiB = buildBitmap(wraithB, wraithPalette)

        // Gulyabani (Iron-horned Bronze Brute)
        val brutePalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF090D14.toInt(),
            'S' to 0xFF283548.toInt(), // basalt body
            'L' to 0xFF475569.toInt(), // rock highlight
            'B' to 0xFF9A6627.toInt(), // bronze armor
            'G' to 0xFFE5B443.toInt(), // gold trim
            'E' to 0xFFF97316.toInt(), // ember eyes
            'H' to 0xFFCBD5E1.toInt(), // iron horns
        )
        val bruteA = arrayOf(
            "..HH........HH..",
            "..KHK.KKKK.KHK..",
            "...KKKKLLKKKK...",
            "...KLSEKKESLK...",
            ".KKBGGSSSSGGBKK.",
            "KBBGGBBBBBBGGBBK",
            "KBBSSSLSSSLSSBBK",
            "KSKSSBBGGBBSSKSK",
            "KSK.KBBBBBBK.KSK",
            "KK..KSSKKSSK..KK",
            "....KSSK.KSSK...",
            "....KBBK.KBBK...",
            "....KKKK.KKKK...",
        )
        val bruteB = arrayOf(
            "..HH........HH..",
            "..KHK.KKKK.KHK..",
            "...KKKKLLKKKK...",
            "...KLSEKKESLK...",
            ".KKBGGSSSSGGBKK.",
            "KBBGGBBBBBBGGBBK",
            "KBBSSSLSSSLSSBBK",
            "KSKSSBBGGBBSSKSK",
            ".KK.KBBBBBBK.KK.",
            "....KSSKKSSK....",
            "...KSSK..KSSK...",
            "...KBBK..KBBK...",
            "...KKKK..KKKK...",
        )
        gulyabaniA = buildBitmap(bruteA, brutePalette)
        gulyabaniB = buildBitmap(bruteB, brutePalette)

        // Demir Kurt (Stage 1 Boss: Ancient Armored Iron Wolf, 24x20)
        // Features dark iron armor plates, glowing turquoise eyes, golden tamga runes & metallic claws
        val demirKurtPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF05080F.toInt(), // deep ink outline
            'D' to 0xFF141C2B.toInt(), // dark charcoal fur/shadow
            'M' to 0xFF283548.toInt(), // cold steel fur
            'I' to 0xFF4B5E78.toInt(), // forged iron armor plate
            'L' to 0xFF94A3B8.toInt(), // steel edge highlight / claws
            'G' to 0xFFF2C94C.toInt(), // ancient golden tamga runic markings
            'B' to 0xFFB47B38.toInt(), // bronze trim
            'T' to 0xFF22D3EE.toInt(), // glowing turquoise eye & spirit core
            'C' to 0xFFA5F3FC.toInt(), // bright turquoise iris highlight
            'W' to 0xFFF1F5F9.toInt(), // razor fangs
        )
        val wolfFrameA = arrayOf(
            ".................KK.KK..",
            "................KMIKIK..",
            "....KKK........KMILMIK..",
            "...KMMMK..KKKKKMIIMIIK..",
            "..KMDDMMKKIIIIIIMIMTCKK.",
            ".KMDMDMMKIBGGGBBIIIMMMK.",
            ".KDDMMMMKIIIBIIIMMMLWMK.",
            "KDDMIIIMKMIGGGIMMMMMKK..",
            "KDDMIIIMKMMITIMMDMMWWK..",
            "KDDMMMMMKMMIIIMMMDMMMKK.",
            ".KDDMMMMMKMMBMMKMMMWWK..",
            "..KKDDDDMMKMMMMKMMKKK...",
            "...KDDKDDDDMMMMKKDK.....",
            "...KMIK.KDDMKDDKMIK.....",
            "..KMILK.KMIKKMIKILK.....",
            "..KIIK..KILKKILKKIK.....",
            "..KLLK..KLLKKLLKLLK.....",
            ".KLLLK.KLLLKLLLKLLK.....",
            ".KKKKK.KKKKKKKKKKKK.....",
            "........................",
        )
        val wolfFrameB = arrayOf(
            ".................KK.KK..",
            "...KKK..........KMIKIK..",
            "..KMMMK........KMILMIK..",
            ".KMDMDMKK.KKKKKMIIMIIK..",
            "KMDMDMMMKKIIIIIIMIMTCKK.",
            "KDDMMMMMKIBGGGBBIIIMMMK.",
            ".KDDMMMMKIIIBIIIMMMLWMK.",
            ".KDDIIIMKMIGGGIMMMMMKK..",
            "..KMIIIMKMMITIMMDMMWWK..",
            "..KMMMMMKMMIIIMMMDMMMKK.",
            "..KKMMMMMKMMBMMKMMMWWK..",
            "...KDDDDMMKMMMMKMMKKK...",
            "..KDDK.DDDDMMMMKKDK.....",
            "..KMIK..KDDMKDDKMIK.....",
            ".KMILK..KMIK.KMIKILK....",
            ".KIIK...KILK.KILKKIK....",
            ".KLLK...KLLK.KLLKLLK....",
            "KLLLK..KLLLK.KLLKLLK....",
            "KKKKK..KKKKK.KKKKKKK....",
            "........................",
        )
        demirKurtA = buildBitmap(wolfFrameA, demirKurtPalette)
        demirKurtB = buildBitmap(wolfFrameB, demirKurtPalette)
        demirKurtFlash = buildSolidSilhouette(wolfFrameA, 0xFFE2F9FF.toInt())

        // XP Crystals
        gemTurquoise = buildBitmap(
            arrayOf(
                "...K...",
                "..KTK..",
                ".KTLTK.",
                "KTLWLTK",
                ".KTDTK.",
                "..KDK..",
                "...K...",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF042F3E.toInt(),
                'D' to 0xFF0891B2.toInt(),
                'T' to 0xFF22D3EE.toInt(),
                'L' to 0xFFA5F3FC.toInt(),
                'W' to 0xFFFFFFFF.toInt(),
            ),
        )
        gemGold = buildBitmap(
            arrayOf(
                "...K...",
                "..KGK..",
                ".KGLGK.",
                "KGLWLGK",
                ".KGOGK.",
                "..KOK..",
                "...K...",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF3E2707.toInt(),
                'O' to 0xFFB45309.toInt(),
                'G' to 0xFFF2C94C.toInt(),
                'L' to 0xFFFEF08A.toInt(),
                'W' to 0xFFFFFFFF.toInt(),
            ),
        )
        gemRadiant = buildBitmap(
            arrayOf(
                "....K....",
                "...KLK...",
                ".K.KWLK..",
                ".KKTLGKK.",
                "KLWTTGWLK",
                ".KKDLGKK.",
                ".K.KDK.K.",
                "...KDK...",
                "....K....",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF082F49.toInt(),
                'D' to 0xFF0284C7.toInt(),
                'T' to 0xFF22D3EE.toInt(),
                'G' to 0xFFF2C94C.toInt(),
                'L' to 0xFFFEF9C3.toInt(),
                'W' to 0xFFFFFFFF.toInt(),
            ),
        )

        // Ancient Bronze Brazier (2 flickering frames)
        val brazierPalette = mapOf(
            '.' to 0x00000000,
            'K' to 0xFF0A0E16.toInt(),
            'B' to 0xFF9C6B32.toInt(),
            'G' to 0xFFD49B4B.toInt(),
            'D' to 0xFF5A3714.toInt(),
            'O' to 0xFFEA580C.toInt(),
            'Y' to 0xFFFACC15.toInt(),
            'W' to 0xFFFEF9C3.toInt(),
        )
        brazierA = buildBitmap(
            arrayOf(
                ".....Y......",
                "....OYO.....",
                "...OYYYO....",
                "...OYWYO....",
                "..OYYYYYO...",
                ".KGGGGGGGK..",
                ".KBBBBBBBK..",
                "..KDDDDDK...",
                "..K.KBK.K...",
                ".K..KBK..K..",
                ".K..KDK..K..",
                "KK..KKK..KK.",
            ),
            brazierPalette,
        )
        brazierB = buildBitmap(
            arrayOf(
                "......Y.....",
                ".....OYO....",
                "....OYYO....",
                "...OYWYOO...",
                "..OYYYYYO...",
                ".KGGGGGGGK..",
                ".KBBBBBBBK..",
                "..KDDDDDK...",
                "..K.KBK.K...",
                ".K..KBK..K..",
                ".K..KDK..K..",
                "KK..KKK..KK.",
            ),
            brazierPalette,
        )

        // Carved Stone Obelisk with Glowing Turkic Runes
        obelisk = buildBitmap(
            arrayOf(
                "....KKKK....",
                "...KLLLLK...",
                "..KLSSSSSK..",
                "..KSSTTSSK..",
                "..KSSSTSSK..",
                "..KSSTTSSK..",
                "..KSSSTSSK..",
                "..KSTTTSSK..",
                "..KSSSTSSK..",
                "..KSTSTSSK..",
                "..KSSSTSSK..",
                ".KKBBBBBBKK.",
                ".KDDDDDDDDK.",
                "KSSSSSSSSSSK",
                "KKKKKKKKKKKK",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF060B13.toInt(),
                'S' to 0xFF1F324B.toInt(),
                'L' to 0xFF3A5678.toInt(),
                'T' to 0xFF22D3EE.toInt(),
                'B' to 0xFF9C6B32.toInt(),
                'D' to 0xFF4D3112.toInt(),
            ),
        )

        // Gök Kılıcı orbiting sky blade (points right along +X)
        gokBlade = buildBitmap(
            arrayOf(
                "............LL..",
                "..........LLTTK.",
                "....G...LLTTWWK.",
                "...KGGLLTTWWTTK.",
                "..KBBBBTTWWTTK..",
                "..KGGDDTTTTK....",
                "...KG..TTKK.....",
                "........K.......",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF061621.toInt(),
                'T' to 0xFF22D3EE.toInt(),
                'L' to 0xFF67E8F9.toInt(),
                'W' to 0xFFECFEFF.toInt(),
                'G' to 0xFFF2C94C.toInt(),
                'B' to 0xFFB47B38.toInt(),
                'D' to 0xFF6B421A.toInt(),
            ),
        )

        // Tengri'nin Gazabı evolved blade
        tengriBlade = buildBitmap(
            arrayOf(
                "...............W..",
                "............LLGGK.",
                ".....G....LLGGWWK.",
                "....KGG.LLGGTTWWK.",
                "...KGGGLGGTTWWWWK.",
                "..KBBBGGTTWWTTGK..",
                "..KGGDDTTTTGGK....",
                "...KGG.TTTGGK.....",
                "....K...GGKK......",
                ".........K........",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF0A1220.toInt(),
                'T' to 0xFF22D3EE.toInt(),
                'L' to 0xFFA5F3FC.toInt(),
                'W' to 0xFFFFFFFF.toInt(),
                'G' to 0xFFF2C94C.toInt(),
                'B' to 0xFFD97706.toInt(),
                'D' to 0xFF78350F.toInt(),
            ),
        )

        // Ateş Oku (fire arrow pointing right)
        fireArrow = buildBitmap(
            arrayOf(
                "RR.......OO..",
                ".ROBBBBBBYYYK",
                "ROOBBBBBBYYWK",
                ".ROBBBBBBYYYK",
                "RR.......OO..",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF450A0A.toInt(),
                'B' to 0xFF7C2D12.toInt(),
                'R' to 0xFFEF4444.toInt(),
                'O' to 0xFFF97316.toInt(),
                'Y' to 0xFFFACC15.toInt(),
                'W' to 0xFFFEF9C3.toInt(),
            ),
        )

        // Bozkurt'un Alevi (blazing wolf-fire arrow pointing right)
        flameArrow = buildBitmap(
            arrayOf(
                "RR..OR....ROO..",
                "ORROOORROOYYWWK",
                ".ROOYYYYYYYWWWK",
                "ORROOORROOYYWWK",
                "RR..OR....ROO..",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF450A0A.toInt(),
                'R' to 0xFFDC2626.toInt(),
                'O' to 0xFFF97316.toInt(),
                'Y' to 0xFFFDE047.toInt(),
                'W' to 0xFFFFFFFF.toInt(),
            ),
        )

        // Demir Balta (heavy spinning steel axe)
        ironAxe = buildBitmap(
            arrayOf(
                "....KKK..KKK...",
                "...KLLK..KLLK..",
                "..KLLSSKKSSLLK.",
                "..KLLSSBBSSLLK.",
                "..KLLSSBBSSLLK.",
                "...KLKKBBKKLK..",
                "....K..BB..K...",
                ".......DD......",
                ".......BB......",
                ".......DD......",
                ".......GG......",
                ".......KK......",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF0A0F18.toInt(),
                'S' to 0xFF64748B.toInt(),
                'L' to 0xFFCBD5E1.toInt(),
                'B' to 0xFF9C6B32.toInt(),
                'D' to 0xFF5A3714.toInt(),
                'G' to 0xFFD99B43.toInt(),
            ),
        )

        // Dağ Parçalayan (molten golden-orange evolved battleaxe)
        mountainAxe = buildBitmap(
            arrayOf(
                "...KKKK..KKKK...",
                "..KYYOOKKOOYYK..",
                ".KYYOOOGGOOOYYK.",
                ".KYYOGGWWGGGOYK.",
                ".KYYOOGBBGOOYYK.",
                "..KOOOKBBKOOOK..",
                "...KK..GG..KK...",
                ".......BB.......",
                ".......DD.......",
                ".......GG.......",
                ".......OO.......",
                ".......KK.......",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF1C0F06.toInt(),
                'O' to 0xFFEA580C.toInt(),
                'Y' to 0xFFFACC15.toInt(),
                'W' to 0xFFFEF9C3.toInt(),
                'G' to 0xFFF59E0B.toInt(),
                'B' to 0xFFB45309.toInt(),
                'D' to 0xFF78350F.toInt(),
            ),
        )

        // Ancient Bronze-Gold Runic Treasure Chest
        treasureChest = buildBitmap(
            arrayOf(
                "..KKKKKKKKKK..",
                ".KGGGGGGGGGGK.",
                "KGBBBBBBBBBBGK",
                "KGDDTTGGTTDDGK",
                "KKKKKKKKKKKKKK",
                "KGBBGGWWGGBBGK",
                "KGDDGGYYGGDDGK",
                "KGBBBBBBBBBBGK",
                "KDDDDDDDDDDDDK",
                ".KKKKKKKKKKKK.",
            ),
            mapOf(
                '.' to 0x00000000,
                'K' to 0xFF0A0D14.toInt(),
                'G' to 0xFFF2C94C.toInt(),
                'Y' to 0xFFFACC15.toInt(),
                'W' to 0xFFFEF9C3.toInt(),
                'B' to 0xFFA46B2A.toInt(),
                'D' to 0xFF5A3714.toInt(),
                'T' to 0xFF22D3EE.toInt(),
            ),
        )
    }

    private fun buildBitmap(rows: Array<String>, palette: Map<Char, Int>): ImageBitmap {
        val height = rows.size
        val width = rows.maxOf { it.length }
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val row = rows[y]
            for (x in 0 until width) {
                val ch = if (x < row.length) row[x] else '.'
                pixels[y * width + x] = palette[ch] ?: 0
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private fun buildSolidSilhouette(rows: Array<String>, color: Int): ImageBitmap {
        val height = rows.size
        val width = rows.maxOf { it.length }
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val row = rows[y]
            for (x in 0 until width) {
                val ch = if (x < row.length) row[x] else '.'
                pixels[y * width + x] = if (ch != '.') color else 0
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}
