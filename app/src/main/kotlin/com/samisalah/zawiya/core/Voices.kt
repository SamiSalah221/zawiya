package com.samisalah.zawiya.core

/**
 * Mahmoud Khalil Al-Hussary's teaching recitation, a file for each verse. Made by tools/husary.py, so change the script and not this file.
 * None of the sound ships with the app. guard/Recitation.kt downloads it, and checks each file against what is written here.
 */
object Voices {
    class Recording(val size: Int, val sha256: String)

    const val SITE = "https://mirrors.quranicaudio.com/everyayah/Husary_Muallim_128kbps/"

    /** Every file, by its name. */
    val all: Map<String, Recording> = linkedMapOf(
        "001001.mp3" to Recording(126986, "f4dff7d7b3624f4ad760f147425d6b63381d12852e258717641f9b605944dcb6"),
        "001002.mp3" to Recording(133130, "9717bbf9cf97e0ab38c59890e4e56a5533078073d7bcf34a9a51b7b4f89ef863"),
        "001003.mp3" to Recording(96266, "f58ae5ff1f7b056d22d29d17161d84e1e6ec3232d35099e2ec92ded07d49e56b"),
        "001004.mp3" to Recording(96266, "4c0c5741098f0599a3133492e6dd8a2cdf3c716ff732a78064c4a3749284cccd"),
        "001005.mp3" to Recording(149514, "26ce1573bf520355a77b7cf674b162cb98769558436f87dfb4abeddd11d3db68"),
        "001006.mp3" to Recording(114698, "e13a1b33937d53fa3236d00b054ed0ddf8f5ff49b21ecebc2f98dc4f294af839"),
        "001007.mp3" to Recording(329738, "b9dd9a11289b55bbdd6c0e8d739a6340c22093fa7366c971710194a55206b77e"),
        "103001.mp3" to Recording(69642, "0ed2bbb802e7f99a7d31442521e5478bcdc23f2803a4382793b905a9747f95eb"),
        "103002.mp3" to Recording(165898, "cfbe3ca8143fdb4e24a11770dcb3c315535b630b15250fa09d43a4dca1b44eca"),
        "103003.mp3" to Recording(358410, "b0073dd314168cbb83ec2e4da60c8765cca124c2da0edb1e5449a56734ff3ab6"),
        "105001.mp3" to Recording(184330, "92c9981d6e5838a3e1f5de1d7ba79a114bcc5b47780c5965d28d14714cae95f3"),
        "105002.mp3" to Recording(167946, "6ff1b36aad121869f406bd8dec7811e887ee93b6ae678630b99aaa4a30705d13"),
        "105003.mp3" to Recording(157706, "d9fa167256c9056c6ff86dc7516abbdd0d09a1e044fded310fc875e20b275964"),
        "105004.mp3" to Recording(180234, "f5e717ba7687efa880c6302a8fdc093ad5e54d502dda642c1fea0d49e104cd41"),
        "105005.mp3" to Recording(139274, "e5f7409b2ae5c3a22d342a04e2d590d9dc02cf5e9487712089cc1d3f371cff72"),
        "106001.mp3" to Recording(104458, "8b75720590c0ecfaab2ff64fb29bbe1628c5bd4adb4e9ba34168eef822046f1b"),
        "106002.mp3" to Recording(188426, "9f23f7b7da45d445730302a37ff4e2edae6833edaa424fbca9410dc9a9db5589"),
        "106003.mp3" to Recording(145418, "4161649bd2b206b4892fbc32485f6fbedd2e3688e6512a915a4c5f1d2a978b56"),
        "106004.mp3" to Recording(245770, "6d1cc728ff975c74ad28a4879e4982c51235a52e43e14b92747ad995e2bc4e46"),
        "107001.mp3" to Recording(196618, "33637fe3d96515cb8598583bdc12a88a7e6bde1944da586d1148e5e91f7abb3e"),
        "107002.mp3" to Recording(143370, "18d079f18db093f2eab9d2040d3f65604f0af4c1974969eff560a0d90f5eecb5"),
        "107003.mp3" to Recording(176138, "209ef3f4034969a36cc839aa202ee5b82cbcbcba6eb6682f2c00a33f3f19404e"),
        "107004.mp3" to Recording(63498, "b32c9cf39a1af65db886b25fb17c6cfe1cd93c623110710bf86ffffd73078332"),
        "107005.mp3" to Recording(172042, "aeaacbdc51634d352a89a4bf39877c4d5ccc52deccdf52818c4a4f894ec71eaa"),
        "107006.mp3" to Recording(120842, "5ea230c06ec0a84c71d743f6768c1946a680f1904e4cc3b7bd0a5e2900884515"),
        "107007.mp3" to Recording(124938, "536ea69175c64fb7fad47ca76267a7c2f505bc3963db6d4010aebbcd499f28b7"),
        "108001.mp3" to Recording(151562, "5f443b93f78bf438f90e8dd49a4a9f16b64af5df955ea5cf0e9adb331e05a053"),
        "108002.mp3" to Recording(110602, "3ba34902d916a8bd17f2f8c6175557e94cd0b6081a12d5d2f437a5e1d44d80b9"),
        "108003.mp3" to Recording(141322, "f18f8d230245136e8439661e812f0d7f0aeef24cf69bf68df8f91c51e45fcfde"),
        "109001.mp3" to Recording(137226, "5d4e6f82d0bb1c2a16a647900e5f30a3675a3563c6b011f2535c8cb27e9e2f27"),
        "109002.mp3" to Recording(129034, "c94c50a60f89741cbc341440438cfd80628cf14da5abde167abf3a99e6d0d37d"),
        "109003.mp3" to Recording(172042, "efc201ceb45512c58ccea603f50e973fa1ec5130361602634ab5672c03e6fd26"),
        "109004.mp3" to Recording(147466, "9f46d0a5d8f19af6e26c1fc960cdd6910afc0a1a2487f2f43e53162c2eb7a8f6"),
        "109005.mp3" to Recording(178186, "6b83d5a133b0403fe107c316424e3c360b1aadb872f11a689a401ef943a246df"),
        "109006.mp3" to Recording(126986, "bfeb5386b3d23d1ffa99a32dec86dcb303f24a2ed58dc48951c0b6f7930c74dd"),
        "110001.mp3" to Recording(157706, "a292eab2b1e88c4cdcaaa12e5b0864b7285abf5f1ed07684ce1a27acc83b9045"),
        "110002.mp3" to Recording(210954, "8f14276d2400136a7994a6f0e6cef167a1e8be040681a767b53e25c82618d6d2"),
        "110003.mp3" to Recording(294922, "28ced3c776d406ceb45b8e25839441078d4e4f1de4c726450ed61774bb4a8828"),
        "112001.mp3" to Recording(98314, "0b16ecd06a0fc6542000fa22943cf71d248ad085606abdae93ff30ae9b887a93"),
        "112002.mp3" to Recording(94218, "14e9cfdd371e7aae4f6e259e28a7e66244445fd0552badaaa2ffe9219be746b2"),
        "112003.mp3" to Recording(98314, "a6d10a34e788750ab2ca578d0e05b0d4e70c1985fdd45ae8f704dc917fbd7eca"),
        "112004.mp3" to Recording(137226, "47f4d7a3e1999ca99588caccd271e788dc5eacd2a311dedc312f33c12ea1941e"),
        "113001.mp3" to Recording(104458, "b4b381cd16a87dda3f45f923e6388e6e44787a10bfc6992c19389be147991d81"),
        "113002.mp3" to Recording(96266, "1a82d339ba76d91b12ffd582d5586878d451f4c08eb6c899c045ffdb68b70b81"),
        "113003.mp3" to Recording(124938, "194d28136f236c5800f4709d78e0bfd145b4ebb7728d54cf78812ce3ff9f3575"),
        "113004.mp3" to Recording(139274, "4e570d4c4fed9cf890eb47f090ff083c30d3d987a47b94941b0c5d3a6360205d"),
        "113005.mp3" to Recording(145418, "98f6b4afb7e69a3c2051cbbda0e7167a5ab8c4435889dd9fcb7a8d6a880f7b1b"),
        "114001.mp3" to Recording(120842, "9dd08d9b862257f7a41b516a9208e34e3456b9e90ca142127555c2dd9620969b"),
        "114002.mp3" to Recording(79882, "05c66f80d669635393847b7eebbd1c5263d33dc90d59fe05269c5ddc2c3741ba"),
        "114003.mp3" to Recording(81930, "d9bb596223119389fb7fa33d46c75c6f2c309b109ead9fecd48a25aede0b1233"),
        "114004.mp3" to Recording(139274, "912105b3dac55d6922ec48a3ad45fe9a12c58759506f0faa4078085f076f1393"),
        "114005.mp3" to Recording(147466, "6e1249cc5e48e9c8376b961380e0593875d2b7cf6200b24f5b9709321a0fe2e4"),
        "114006.mp3" to Recording(186378, "010db0dcd7fda9f2339e8ae46c361b3d9c0c0cb39e87891f9896cb3cde5c7b54"),
    )

    /** All of them together, in bytes. */
    const val TOTAL = 7903762L

    /** The files that don't end with room to say them back. */
    val noRoom: Set<String> = setOf("107004.mp3")

    /** The sound of one verse, or null when there is no such verse here. */
    fun line(n: Int, ayah: Int): String? = (n.toString().padStart(3, '0') + ayah.toString().padStart(3, '0') + ".mp3").takeIf { it in all }

    /** A whole surah, its verses in order. */
    fun whole(n: Int): List<String> = generateSequence(1) { it + 1 }.map { line(n, it) }.takeWhile { it != null }.filterNotNull().toList()
}
