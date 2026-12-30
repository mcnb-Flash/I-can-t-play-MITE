package name.icpm.item

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.Filterable
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.WrittenBookContent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * R196 ItemReferencedBook.java:7-117 —— 九本「Father Phoonzang」参考书。
 *
 * 判决源：MITE 1.6.4 R196 官方反编译 `ItemReferencedBook.java`
 * - BOOK_BOAT..BOOK_TEMPLE = 1..9
 * - 每本 author="Father Phoonzang"、title="* <Name> *"、xp_reward=100
 * - reference_index = 1..9，flavor_text = "A tattered manuscript bound in old leather. The prose is strange yet somehow familiar"
 * - 原文逐字取自 generateBookContents(int index)
 *
 * 1.21.11 以独立注册物品 + DataComponents.WRITTEN_BOOK_CONTENT 表达，
 * 阅读经验与「每人每本一次」持久化见 ICPMReferencedBookReadMixin。
 */
object ICPMReferencedBooks {

    const val XP_REWARD = 100
    const val FLAVOR_TEXT = "A tattered manuscript bound in old leather. The prose is strange yet somehow familiar"

    data class ReferenceBook(
        val index: Int,
        val id: String,
        val title: String,
        val author: String,
        val pages: List<String>
    )

    @JvmField
    val BOOKS: List<ReferenceBook> = listOf(
        ReferenceBook(
            1, "referenced_book_boat", "* Boat *", "Father Phoonzang",
            listOf(
                "* Boat *\n\nThe waters of life do move as the weather, and in life as the waters, thee shall know both calm and storm. He that must embrace the storm shall soon be swept away, while he that learns to navigate,",
                "shall make his own journey.\n\nWhen thy fear has turned to anger, thee has lost thy soul, and shall make the devil laugh. But to still thy tongue and become amazed, thee begets enlightenment, and thus shall thee know",
                "bliss.\n\nThus may one discover a craft, and sail upon the waters. Thus may one discover thyself, and sail upon life."
            )
        ),
        ReferenceBook(
            2, "referenced_book_crypt", "* Crypt *", "Father Phoonzang",
            listOf(
                "* Crypt *\n\nIn the land of the Dead shall thee travel, an isle of ghosts and demons. For as thy knowledge be rooted in history past, thy thoughts shall be but echoes from the crypts of the lost and the dead.",
                "They that stare blindly into the hall of the past shall see not, while he that stands aloof and notes carefully, shall find the secrets which lie nestled along its outskirting waters.\n\nTo embrace the dead as if truth, is to dwell",
                "in darkened crypts. To cast thine eyes upon the radiant sun, let this be thy truth.\n\nThus may one escape the crypt, and depart the island cube. Thus may one escape the past, and depart the island mind."
            )
        ),
        ReferenceBook(
            3, "referenced_book_crystal", "* Crystal *", "Father Phoonzang",
            listOf(
                "* Crystal *\n\nThe Mind of Man doth speak a tongue all its own, beyond language and words. So too, doth the mind live in meanings and symbols, comprised of transient glimpses which signify its ephemeral understanding.",
                "As likened unto the crystal orbs of old mystics, piercing the veils of the unknown as a channel for hidden knowledge, likewise the mind makes crystal its symbols, that from this may be wrested forth the perceptions of the man.",
                "The Dragon for \"D\", the first of a word, and Obelisk for \"O\", that which should follow. The Moon stands for \"M\", and Island for \"I\", which is marked by the sign of the Cross. The Nether and Night, the realms of the dark, reveal the letter of \"N\"",
                "behind Death. And as the Star signs for Astral, let this be the \"A\", and lastly the Egg which is \"E\".\n\nThus may thee glimpse one meaning of the crystal, which lies branched among many thousands of combinations. Thus may",
                "thee glimpse one meaning of life, which lies branched among many thousands of dimensions."
            )
        ),
        ReferenceBook(
            4, "referenced_book_dragon", "* Dragon *", "Father Phoonzang",
            listOf(
                "* Dragon *\n\nInside a dragon's lair doth Man wander, in pursuit of his fulfillment, a monster behind every shadow lurking. His inner dreams doth hunger for noble rewards, while his world doth comprise naught but",
                "fruitless conflict and frustration. Only he that yet looks again at all he hath discovered, may find hidden the new meanings which lie concealed between the cracks of his brittle knowledge.\n\nThus may one brave the shadowy dragons,",
                "and discover the hidden treasures of the labyrinth. Thus may one brave his shadowy fears, and discover the hidden treasures of life."
            )
        ),
        ReferenceBook(
            5, "referenced_book_globe", "* Globe *", "Father Phoonzang",
            listOf(
                "* Globe *\n\nAs one journey leads yet into another, so too doth all life continue onward. Within one seed doth lie the secrets of the universe, within one cell the secrets of life, and within thee the secrets of thy",
                "mystery.\n\nTHOU ART THE KEY."
            )
        ),
        ReferenceBook(
            6, "referenced_book_serpent", "* Serpent *", "Father Phoonzang",
            listOf(
                "* Serpent *\n\nAs the serpent winds and coils, so shall thy journey through life. He that comprehends the serpent shall ascend its mighty towers, while he that sets forth unknowing shall but sail endlessly within clouds",
                "of confusion and without enlightenment.\n\nThus may one engage the mists of darkness and glimpse the light, and recognize the harbour of his twining purpose. Thus may one engage the mists of life and glimpse the light, and recognize",
                "the course of his twining destiny."
            )
        ),
        ReferenceBook(
            7, "referenced_book_sphinx", "* Sphinx *", "Father Phoonzang",
            listOf(
                "* Sphinx *\n\nAnd a vat of slugs shall be her womb, for amongst the hideous and foul doth the seed of her spirit lie waiting. From a bed of salt upon the pool of churning waters shall come the immaculate rebirth, and",
                "deliverance from the Sea of Chaos.\n\nSo likened too is the life of man, born into a sea of strange voices, living in the land of salt, forever searching for the secret silent whisper that will ignite him, that he may open his eyes",
                "and stand free against the sky.\n\nThus may one discover a bridge, and ascend from the bubbling turmoil. Thus may one discover thyself, and ascend from the chaos of life."
            )
        ),
        ReferenceBook(
            8, "referenced_book_star", "* Star *", "Father Phoonzang",
            listOf(
                "* Star *\n\nAs thy gaze doth turn to the heavens to behold the mystery of the stars, thee looks into the mirror of thy soul. Dost thou see the deep well of all things. Or only the swirling chaos of anarchy in motion.",
                "Therein doth the memories of past meet the visions of future, and therein lies the inevitable destiny of all Men. To divine the order from the chaos, the beauty within the cascading tumult of the world in which he is both surrounded and a part. This is the",
                "unique gift of Man, that by which he alone is separated from all others. This is his purpose, his significance, and his meaning. This is that by which he doth witness the relentless torrents of change, as all life doth move both within him and",
                "without, and from thus divine order, that he might realize his purpose and his meaning.\n\nLook upon life as thee may look upon the stone. And create thee then thine own order. Look first at a man, and if thee looks",
                "rightly, then soon shall ye come full circle. Then look beneath him, and if thee looks rightly, then soon shall thee once again come full circle.\n\nThus may thee divine the puzzle from the pieces, and from it",
                "derive thy solutions. Thus may thee divine the order from the chaos, and from it derive thy meanings."
            )
        ),
        ReferenceBook(
            9, "referenced_book_temple", "* Temple *", "Father Phoonzang",
            listOf(
                "* Temple *\n\nThe complexities of life do distract and disorient, and thee shall know the turmoil of fear and uncertainty. He that hath not foundation shall in wandering suffer, while he that hath sanctuary shall",
                "know peace and stability. Discover thee the builder, that thee may light thine eyes. For rooted within him lies the knowledge of structure.\n\nFrom encircling waters wrest thee the works of the stones. As thee make sacrifice twixt all",
                "four corners thy labor shall not be in vain, for the opaque yielded from the stone will be transformed, and thee shall behold the radiant light.\n\nThus may one discover a haven, and assuredly travel onward. Thus may one",
                "discover thyself, and assuredly travel through life."
            )
        )
    )

    @JvmStatic
    fun content(book: ReferenceBook): WrittenBookContent =
        WrittenBookContent(
            Filterable.passThrough(book.title),
            book.author,
            0,
            book.pages.map { Filterable.passThrough<Component>(Component.literal(it)) },
            true
        )

    /**
     * R196 ItemReferencedBook.getReferenceIndex(ye)：按 NBT reference_index 取索引。
     * 1.21.11 用独立注册物品，按物品 id 反查索引。
     */
    @JvmStatic
    fun indexOf(stack: ItemStack): Int {
        val id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.item)
        if (id.namespace != "icpm") return 0
        return BOOKS.firstOrNull { it.id == id.path }?.index ?: 0
    }

    // ========== 阅读记录（R196 jv.java:88,201-206,253-258,267-285）==========
    private val READ_BY_UUID: MutableMap<UUID, MutableSet<Int>> = ConcurrentHashMap()

    @JvmStatic
    fun getReadIndices(uuid: UUID): Set<Int> = READ_BY_UUID[uuid] ?: emptySet()

    @JvmStatic
    fun setReadIndices(uuid: UUID, indices: Collection<Int>) {
        READ_BY_UUID[uuid] = HashSet(indices)
    }

    /**
     * R196 jv.java:272-285 addToReferencedBooksRead：
     * 每人每本只发一次 XP（100 经验点，对应 1.6.4 addExperience），九本全读后授予启蒙提示。
     */
    @JvmStatic
    fun recordRead(player: ServerPlayer, index: Int) {
        if (index < 1 || index > 9) return
        val read = READ_BY_UUID.computeIfAbsent(player.uuid) { HashSet() }
        if (!read.add(index)) return
        player.giveExperiencePoints(XP_REWARD)
        if ((1..9).all { read.contains(it) }) {
            // R196 kp.enlightenment；本平台无成就体系，以聊天提示表达等价提示语义
            player.sendSystemMessage(
                Component.literal("Enlightenment: You have read the collected works of Father Phoonzang.")
                    .withStyle(ChatFormatting.GOLD)
            )
        }
    }
}
