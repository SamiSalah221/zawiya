# The prayer stand

A small arched niche for your phone. You set the phone in it, it goes quiet, and you pray.

It is shaped like the corner in the app's icon: an arch in front, an arch on each side, and a small door at the bottom for the cable. A round NFC sticker sits behind the back, so the app knows when the phone is resting.

![The empty stand](pictures/empty.jpg)

![The stand with a phone in it](pictures/front.jpg)

**Nobody has printed this one yet.** I checked the shape on a computer, down to how it slices and how it holds a tap, but there is no real print behind it. If you make one, please [say how it went](https://github.com/SamiSalah221/zawiya/issues/new/choose).

## What fits

Phones from 65 x 140 mm up to 82 x 168 mm, up to 14 mm thick, with the case on. The phone leans back 20 degrees and the bottom stays open in the middle.

The stand is 90 mm wide, 129 mm deep and 180 mm tall.

## Print it

One piece, standing up the way it will be used, just as the file opens. Nothing to glue and no supports.

| | |
|---|---|
| File | `zawiya-stand.3mf` or `zawiya-stand.stl` |
| Printer | Made for a Bambu Lab A1. Anything with 185 mm of height will do |
| Material | PLA |
| Nozzle and layers | 0.4 mm nozzle, 0.2 mm layers |
| Walls | 3 |
| Infill | 15%, gyroid |
| Supports | Off |
| Brim | Off. Add 4 mm if your corners tend to lift |
| Time | About 3 hours 50 minutes, an estimate |
| Plastic | About 89 grams, an estimate |

The time and weight come from slicing it in PrusaSlicer with speeds close to an A1's. Your slicer will give its own numbers, and those are the ones to trust.

Keep metallic and carbon filaments for something else. Metal near the sticker can stop the phone from reading it.

![How it sits on the bed](pictures/print.jpg)

## The sticker

Buy a round NFC sticker, 25 mm across, that says NTAG213. They are thin, cheap and sold in packs. Leave out the ones made for sticking on metal, they are thicker.

It goes on the back of the stand, between the two thin ribs. There is 1.2 mm of plastic between it and the phone there.

![The back, with the sticker in its place](pictures/back.jpg)

**Every phone reads in a different spot, so find yours first.** Many read near the top of their back, others closer to the middle.

1. Leave the case on. In the app, go to Zawiya, Add-ons, Prayer stand, and tap Write the sticker.
2. Lay the back of the phone against the sticker and slide it slowly until you feel it. That writes the sticker, and it shows you the spot.
3. Hold the sticker there and measure from the bottom edge of the phone to the middle of the sticker.
4. The notches on the ribs are 1 cm apart. The lowest one is 7 cm above the shelf and the highest is 13 cm. Put the middle of the sticker at your number.
5. Try it with a bit of tape before you stick it down.

If your number is above 13 cm, start at the highest notch and try from there. If a camera bump or a thick case keeps the phone from reading, try it without the case.

The stand also works without a sticker. The app has a button for that.

## Rubber feet

There are four shallow places underneath for round rubber feet, 10 mm across. You can leave them out, but they keep the stand from sliding and from marking a table.

## Good to know

- **The cable.** There is room for a plug that turns a corner (an L shaped one). A straight plug is too long for the space under the phone. If yours is straight, make the stand taller with `lift=34`.
- **Tapping.** An ordinary tap is fine anywhere on the screen. Don't lean on the top of the phone. A steady push there of about 170 grams starts to tip it back.
- **Heat.** PLA goes soft in a hot car or a sunny window.

## Change the size

The stand is a short Python script, and every size is at the top of it with a note.

```
pip install build123d
python zawiya_stand.py phone_w=78 phone_t=11
```

That writes new STL, 3MF and STEP files into the folder you are in. The ones people change most:

| Name | What it is | Now |
|---|---|---|
| `phone_w` | widest phone, with its case | 82 |
| `phone_t` | thickest phone, with its case | 14 |
| `lean` | how far it leans back, 18 to 22 degrees | 20 |
| `lift` | height of the shelf | 16 |
| `height` | from the shelf to the point of the arch | 176 |
| `reach` | how far the base reaches back. Longer is harder to tip | 112 |
| `sticker` | how wide your sticker is | 25 |

If you would rather use your own CAD program, open `zawiya-stand.step`.

## License

The same as the rest of Zawiya, [MIT](../LICENSE). Print it, change it, give it away or sell it.

## No printer?

Once a real print of it holds up, I'll make finished ones at [Tshkeel Labs](https://tshkeellabs.com), my 3D printing studio. The files stay free either way.
