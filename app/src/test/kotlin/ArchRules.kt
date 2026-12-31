import com.samisalah.zawiya.core.Arch

/** The arch at the top of the closed phone gives way to words and buttons. */
fun archRules() {
    eq(Arch.height(-1, 300, 170, 60), 300, "nothing limits it")
    eq(Arch.height(500, 300, 170, 60), 300, "plenty of room")
    eq(Arch.height(300, 300, 170, 60), 300, "just enough")
    eq(Arch.height(220, 300, 170, 60), 220, "smaller when there's a lot to say")
    eq(Arch.height(170, 300, 170, 60), 170, "as small as it gets")
    eq(Arch.height(169, 300, 170, 60), 60, "then it goes")
    eq(Arch.height(0, 300, 170, 60), 60, "no room at all")
    // a short screen, where the ideal is under what an arch needs
    eq(Arch.height(400, 150, 170, 60), 170, "an arch is never drawn too small to hold its name")
    eq(Arch.height(100, 150, 170, 60), 60, "short and full")
    eq(Arch.height(160, 150, 170, 60), 60, "never taller than the room there is")
    check((0..600).all { r -> listOf(120, 150, 300).all { Arch.height(r, it, 170, 60) <= maxOf(r, 60) } }) { "never taller than the room there is" }; n++
    check((0..600).map { Arch.height(it, 300, 170, 60) }.zipWithNext().all { (a, b) -> b >= a }) { "more room never makes it smaller" }; n++
}
