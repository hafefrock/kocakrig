package com.example.rig

import com.example.model.BodyStyle

/** Detail berwarna di atas badan. [outline] = diberi garis tepi tokoh, [strokeColor] = garis dengan warna sendiri. */
internal class Accent(
    val path: String,
    val fill: Int?,
    val outline: Boolean,
    val strokeColor: Int?,
    val strokeWidth: Float,
)

/** Bentuk tokoh bawaan. Koordinat sama dengan kanvas rig (600 px). */
internal class CharacterPreset(
    val color: Long,
    val torsoFront: String,
    val torso34: String,
    val extraFront: List<String>,
    val extra34: List<String>,
    val underFront: List<Accent>,
    val under34: List<Accent>,
    val accentFront: List<Accent>,
    val accent34: List<Accent>,
    val eyeY: Float,
    val mouthY: Float,
    val eyeSpread: Float,
    val crownY: Float,
    val shoulderY: Float,
    val shoulderX: Float,
    val hipY: Float,
    val hipSpread: Float,
    val arms: Boolean,
    val legs: Boolean,
)

private typealias A = Accent

private val ROUND = CharacterPreset(
    color = 0xFFFDBA74L,
    torsoFront = "M 300 92 C 402 92 468 170 468 272 C 468 378 398 446 300 446 C 202 446 132 378 132 272 C 132 170 198 92 300 92 Z",
    torso34 = "M 294 94 C 398 94 468 170 472 272 C 476 378 400 446 296 446 C 198 446 138 378 142 272 C 146 170 196 94 294 94 Z",
    extraFront = listOf(
        "M 164 186 C 132 162 124 208 148 238 Z",
        "M 436 186 C 468 162 476 208 452 238 Z",
    ),
    extra34 = listOf(
        "M 426 172 C 448 150 458 186 438 214 Z",
        "M 176 188 C 142 162 134 212 160 242 Z",
    ),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 36.0f, mouthY = 38.0f, eyeSpread = 1.08f, crownY = 112.0f,
    shoulderY = 14.0f, shoulderX = 30.0f, hipY = 0.0f, hipSpread = 18.0f,
    arms = true, legs = true,
)

private val TALL = CharacterPreset(
    color = 0xFF60A5FAL,
    torsoFront = "M 300 46 C 362 46 388 86 388 180 C 388 286 392 368 372 418 C 354 452 332 456 300 456 C 268 456 246 452 228 418 C 208 368 212 286 212 180 C 212 86 238 46 300 46 Z",
    torso34 = "M 294 48 C 360 48 394 86 398 180 C 402 286 394 368 372 418 C 352 452 328 456 296 456 C 264 456 238 452 222 416 C 204 366 208 286 218 180 C 224 88 242 48 294 48 Z",
    extraFront = listOf(
        "M 224 102 C 194 74 176 106 204 146 Z",
        "M 376 102 C 406 74 424 106 396 146 Z",
    ),
    extra34 = listOf(
        "M 366 96 C 384 74 402 98 386 132 Z",
        "M 232 104 C 202 74 184 112 212 152 Z",
    ),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = -22.0f, mouthY = -18.0f, eyeSpread = 0.82f, crownY = 66.0f,
    shoulderY = 0.0f, shoulderX = -16.0f, hipY = 0.0f, hipSpread = -12.0f,
    arms = true, legs = true,
)

private val SHORT = CharacterPreset(
    color = 0xFFFB923CL,
    torsoFront = "M 300 174 C 388 174 446 218 448 310 C 450 398 418 448 300 448 C 182 448 150 398 152 310 C 154 218 212 174 300 174 Z",
    torso34 = "M 294 176 C 388 176 452 218 458 310 C 462 398 416 448 294 448 C 182 448 150 398 156 310 C 162 220 212 176 294 176 Z",
    extraFront = listOf(
        "M 184 228 C 154 202 140 242 164 276 Z",
        "M 416 228 C 446 202 460 242 436 276 Z",
    ),
    extra34 = listOf(
        "M 412 218 C 436 196 448 232 426 264 Z",
        "M 192 232 C 160 206 146 248 170 280 Z",
    ),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 112.0f, mouthY = 112.0f, eyeSpread = 1.06f, crownY = 186.0f,
    shoulderY = 56.0f, shoulderX = 20.0f, hipY = 0.0f, hipSpread = 16.0f,
    arms = true, legs = true,
)

private val BOXHEAD = CharacterPreset(
    color = 0xFF34D399L,
    torsoFront = "M 206 86 L 394 86 Q 428 86 428 122 L 428 398 Q 428 440 388 440 L 212 440 Q 172 440 172 398 L 172 122 Q 172 86 206 86 Z",
    torso34 = "M 206 88 L 404 88 Q 438 88 440 124 L 444 398 Q 444 440 402 440 L 218 440 Q 180 440 178 398 L 174 124 Q 174 88 206 88 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 22.0f, mouthY = 24.0f, eyeSpread = 1.0f, crownY = 94.0f,
    shoulderY = 0.0f, shoulderX = 4.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val SPIKY = CharacterPreset(
    color = 0xFFF87171L,
    torsoFront = "M 300 72 C 378 72 424 120 426 205 C 429 294 438 358 410 402 C 384 440 344 448 300 448 C 254 448 214 438 188 400 C 160 356 171 292 174 205 C 176 122 222 72 300 72 Z",
    torso34 = "M 294 74 C 376 74 434 118 442 204 C 450 288 442 356 410 402 C 380 442 338 448 294 448 C 244 448 202 436 184 396 C 164 352 172 288 184 206 C 194 126 230 74 294 74 Z",
    extraFront = listOf(
        "M 206 118 C 178 86 154 118 182 162 Z",
        "M 394 118 C 422 86 446 118 418 162 Z",
        "M 192 128 L 174 58 L 236 88 L 262 28 L 306 78 L 348 22 L 368 84 L 428 56 L 408 128 Z",
    ),
    extra34 = listOf(
        "M 388 112 C 406 86 424 112 408 148 Z",
        "M 218 122 C 186 90 162 128 192 172 Z",
        "M 204 126 L 192 52 L 248 86 L 282 22 L 324 76 L 372 28 L 392 84 L 442 62 L 424 126 Z",
    ),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 0.0f, mouthY = 0.0f, eyeSpread = 1.0f, crownY = 74.0f,
    shoulderY = 0.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val CURLY = CharacterPreset(
    color = 0xFFC084FCL,
    torsoFront = "M 300 72 C 378 72 424 120 426 205 C 429 294 438 358 410 402 C 384 440 344 448 300 448 C 254 448 214 438 188 400 C 160 356 171 292 174 205 C 176 122 222 72 300 72 Z",
    torso34 = "M 294 74 C 376 74 434 118 442 204 C 450 288 442 356 410 402 C 380 442 338 448 294 448 C 244 448 202 436 184 396 C 164 352 172 288 184 206 C 194 126 230 74 294 74 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = listOf(
        A("M 178 168 C 122 152 122 86 176 74 C 188 24 256 14 298 44 C 344 12 414 24 426 76 C 478 88 476 156 424 168 Z", 0xFF2E1F2D.toInt(), true, null, 0.0f),
    ),
    under34 = listOf(
        A("M 182 170 C 126 152 126 86 184 74 C 198 24 268 14 312 44 C 362 12 432 26 444 78 C 488 92 486 154 438 168 Z", 0xFF2E1F2D.toInt(), true, null, 0.0f),
    ),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 16.0f, mouthY = 18.0f, eyeSpread = 1.0f, crownY = 56.0f,
    shoulderY = 0.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val BOB = CharacterPreset(
    color = 0xFFF472B6L,
    torsoFront = "M 300 72 C 378 72 424 120 426 205 C 429 294 438 358 410 402 C 384 440 344 448 300 448 C 254 448 214 438 188 400 C 160 356 171 292 174 205 C 176 122 222 72 300 72 Z",
    torso34 = "M 294 74 C 376 74 434 118 442 204 C 450 288 442 356 410 402 C 380 442 338 448 294 448 C 244 448 202 436 184 396 C 164 352 172 288 184 206 C 194 126 230 74 294 74 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = listOf(
        A("M 162 208 C 154 110 202 52 300 52 C 398 52 446 110 438 208 C 424 196 410 144 396 114 Q 344 134 300 112 Q 256 134 204 114 C 190 144 176 196 162 208 Z", 0xFF3B2421.toInt(), true, null, 0.0f),
    ),
    under34 = listOf(
        A("M 164 212 C 156 110 208 52 302 52 C 402 52 454 110 448 206 C 436 188 424 142 414 116 Q 368 134 326 110 Q 280 134 226 114 C 210 146 188 196 164 212 Z", 0xFF3B2421.toInt(), true, null, 0.0f),
    ),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 14.0f, mouthY = 14.0f, eyeSpread = 1.0f, crownY = 70.0f,
    shoulderY = 0.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val BUN = CharacterPreset(
    color = 0xFFFDA4AFL,
    torsoFront = "M 300 72 C 378 72 424 120 426 205 C 429 294 438 358 410 402 C 384 440 344 448 300 448 C 254 448 214 438 188 400 C 160 356 171 292 174 205 C 176 122 222 72 300 72 Z",
    torso34 = "M 294 74 C 376 74 434 118 442 204 C 450 288 442 356 410 402 C 380 442 338 448 294 448 C 244 448 202 436 184 396 C 164 352 172 288 184 206 C 194 126 230 74 294 74 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = listOf(
        A("M 250 66 C 250 18 350 18 350 66 Z", 0xFF2B1E1C.toInt(), true, null, 0.0f),
        A("M 186 128 C 194 64 244 58 300 58 C 356 58 406 64 414 128 Q 354 96 300 104 Q 246 96 186 128 Z", 0xFF2B1E1C.toInt(), true, null, 0.0f),
        A("M 264 66 Q 300 54 336 66", null, false, 0xFFFB7185.toInt(), 10.0f),
    ),
    under34 = listOf(
        A("M 204 74 C 192 24 282 14 300 60 Z", 0xFF2B1E1C.toInt(), true, null, 0.0f),
        A("M 192 130 C 202 64 252 58 306 58 C 366 58 416 66 428 128 Q 368 96 312 104 Q 254 96 192 130 Z", 0xFF2B1E1C.toInt(), true, null, 0.0f),
        A("M 218 72 Q 254 58 292 68", null, false, 0xFFFB7185.toInt(), 10.0f),
    ),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 10.0f, mouthY = 10.0f, eyeSpread = 1.0f, crownY = 74.0f,
    shoulderY = 0.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val BALD_TUFT = CharacterPreset(
    color = 0xFFA3E635L,
    torsoFront = "M 300 84 C 370 84 412 128 412 198 C 412 276 444 352 418 408 C 394 446 346 448 300 448 C 254 448 206 446 182 408 C 156 352 188 276 188 198 C 188 128 230 84 300 84 Z",
    torso34 = "M 294 86 C 368 86 420 128 424 198 C 428 276 448 352 418 408 C 392 446 342 448 294 448 C 248 448 202 444 180 404 C 156 350 184 276 194 198 C 202 128 234 86 294 86 Z",
    extraFront = listOf(
        "M 206 118 C 178 86 154 118 182 162 Z",
        "M 394 118 C 422 86 446 118 418 162 Z",
    ),
    extra34 = listOf(
        "M 388 112 C 406 86 424 112 408 148 Z",
        "M 218 122 C 186 90 162 128 192 172 Z",
    ),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = listOf(
        A("M 284 86 Q 266 52 246 42", null, false, 0xFF161618.toInt(), 7.0f),
        A("M 300 84 Q 302 40 318 32", null, false, 0xFF161618.toInt(), 7.0f),
        A("M 318 88 Q 344 56 358 50", null, false, 0xFF161618.toInt(), 7.0f),
    ),
    accent34 = listOf(
        A("M 278 88 Q 258 54 240 46", null, false, 0xFF161618.toInt(), 7.0f),
        A("M 296 86 Q 298 42 316 34", null, false, 0xFF161618.toInt(), 7.0f),
        A("M 316 88 Q 340 58 354 54", null, false, 0xFF161618.toInt(), 7.0f),
    ),
    eyeY = 16.0f, mouthY = 16.0f, eyeSpread = 1.0f, crownY = 96.0f,
    shoulderY = 0.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val CAT = CharacterPreset(
    color = 0xFFFCD34DL,
    torsoFront = "M 300 72 C 378 72 424 120 426 205 C 429 294 438 358 410 402 C 384 440 344 448 300 448 C 254 448 214 438 188 400 C 160 356 171 292 174 205 C 176 122 222 72 300 72 Z",
    torso34 = "M 294 74 C 376 74 434 118 442 204 C 450 288 442 356 410 402 C 380 442 338 448 294 448 C 244 448 202 436 184 396 C 164 352 172 288 184 206 C 194 126 230 74 294 74 Z",
    extraFront = listOf(
        "M 184 150 L 178 44 L 266 96 Z",
        "M 416 150 L 422 44 L 334 96 Z",
    ),
    extra34 = listOf(
        "M 342 98 L 414 48 L 418 140 Z",
        "M 192 152 L 182 48 L 274 96 Z",
    ),
    underFront = listOf(
        A("M 196 128 L 194 72 L 242 102 Z", 0xFFF9A8D4.toInt(), false, null, 0.0f),
        A("M 404 128 L 406 72 L 358 102 Z", 0xFFF9A8D4.toInt(), false, null, 0.0f),
    ),
    under34 = listOf(
        A("M 364 102 L 402 72 L 406 120 Z", 0xFFF9A8D4.toInt(), false, null, 0.0f),
        A("M 206 130 L 200 76 L 250 102 Z", 0xFFF9A8D4.toInt(), false, null, 0.0f),
    ),
    accentFront = listOf(
        A("M 204 166 L 146 156", null, false, 0xFF161618.toInt(), 5.0f),
        A("M 206 180 L 148 188", null, false, 0xFF161618.toInt(), 5.0f),
        A("M 396 166 L 454 156", null, false, 0xFF161618.toInt(), 5.0f),
        A("M 394 180 L 452 188", null, false, 0xFF161618.toInt(), 5.0f),
    ),
    accent34 = listOf(
        A("M 264 166 L 206 158", null, false, 0xFF161618.toInt(), 5.0f),
        A("M 266 180 L 210 190", null, false, 0xFF161618.toInt(), 5.0f),
        A("M 426 164 L 474 154", null, false, 0xFF161618.toInt(), 5.0f),
        A("M 426 178 L 474 186", null, false, 0xFF161618.toInt(), 5.0f),
    ),
    eyeY = 10.0f, mouthY = 10.0f, eyeSpread = 1.0f, crownY = 88.0f,
    shoulderY = 0.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val BUNNY = CharacterPreset(
    color = 0xFFF3F4F6L,
    torsoFront = "M 300 108 C 378 108 424 152 426 226 C 429 306 436 364 408 408 C 384 444 344 448 300 448 C 254 448 214 444 190 408 C 162 364 171 306 174 226 C 176 152 222 108 300 108 Z",
    torso34 = "M 294 110 C 376 110 434 152 442 226 C 450 306 442 364 410 408 C 380 444 338 448 294 448 C 244 448 202 442 184 402 C 164 360 172 306 184 226 C 194 154 230 110 294 110 Z",
    extraFront = listOf(
        "M 218 142 C 188 18 262 6 276 124 Z",
        "M 382 142 C 412 18 338 6 324 124 Z",
    ),
    extra34 = listOf(
        "M 340 124 C 358 14 422 24 394 134 Z",
        "M 224 142 C 192 16 270 8 282 124 Z",
    ),
    underFront = listOf(
        A("M 228 124 C 212 44 252 38 260 118 Z", 0xFFFBCFE8.toInt(), false, null, 0.0f),
        A("M 372 124 C 388 44 348 38 340 118 Z", 0xFFFBCFE8.toInt(), false, null, 0.0f),
    ),
    under34 = listOf(
        A("M 352 118 C 366 42 400 48 382 122 Z", 0xFFFBCFE8.toInt(), false, null, 0.0f),
        A("M 234 124 C 216 42 260 38 268 118 Z", 0xFFFBCFE8.toInt(), false, null, 0.0f),
    ),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 36.0f, mouthY = 36.0f, eyeSpread = 1.0f, crownY = 118.0f,
    shoulderY = 16.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val BEAR = CharacterPreset(
    color = 0xFFD97706L,
    torsoFront = "M 300 84 C 392 84 446 142 448 232 C 450 326 444 388 414 424 C 386 448 346 450 300 450 C 254 450 214 448 186 424 C 156 388 150 326 152 232 C 154 142 208 84 300 84 Z",
    torso34 = "M 294 86 C 392 86 450 142 456 232 C 462 326 448 388 414 424 C 384 448 342 450 294 450 C 244 450 202 446 180 418 C 156 382 156 322 164 232 C 172 144 214 86 294 86 Z",
    extraFront = listOf(
        "M 164 134 C 138 72 214 52 238 106 Z",
        "M 436 134 C 462 72 386 52 362 106 Z",
    ),
    extra34 = listOf(
        "M 366 106 C 392 56 454 78 432 134 Z",
        "M 176 138 C 148 74 224 54 248 106 Z",
    ),
    underFront = listOf(
        A("M 234 338 C 234 268 366 268 366 338 C 366 404 234 404 234 338 Z", 0xFFFDE68A.toInt(), false, null, 0.0f),
        A("M 180 120 C 166 86 206 76 220 108 Z", 0xFF92400E.toInt(), false, null, 0.0f),
        A("M 420 120 C 434 86 394 76 380 108 Z", 0xFF92400E.toInt(), false, null, 0.0f),
    ),
    under34 = listOf(
        A("M 252 338 C 252 268 394 268 394 338 C 394 404 252 404 252 338 Z", 0xFFFDE68A.toInt(), false, null, 0.0f),
        A("M 382 108 C 398 78 432 90 420 122 Z", 0xFF92400E.toInt(), false, null, 0.0f),
        A("M 192 122 C 176 88 216 78 230 108 Z", 0xFF92400E.toInt(), false, null, 0.0f),
    ),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 16.0f, mouthY = 18.0f, eyeSpread = 1.0f, crownY = 94.0f,
    shoulderY = 0.0f, shoulderX = 20.0f, hipY = 0.0f, hipSpread = 16.0f,
    arms = true, legs = true,
)

private val FROG = CharacterPreset(
    color = 0xFF4ADE80L,
    torsoFront = "M 300 124 C 386 124 446 168 446 254 C 446 338 438 392 408 426 C 382 448 344 450 300 450 C 256 450 218 448 192 426 C 162 392 154 338 154 254 C 154 168 214 124 300 124 Z",
    torso34 = "M 294 126 C 386 126 452 168 456 254 C 460 338 442 392 410 426 C 380 448 338 450 294 450 C 244 450 202 444 182 420 C 158 386 158 336 166 254 C 174 170 218 126 294 126 Z",
    extraFront = listOf(
        "M 206 144 C 206 68 296 68 296 144 Z",
        "M 304 144 C 304 68 394 68 394 144 Z",
    ),
    extra34 = listOf(
        "M 246 146 C 246 70 334 70 334 146 Z",
        "M 340 144 C 340 72 418 72 418 144 Z",
    ),
    underFront = listOf(
        A("M 222 332 C 222 272 378 272 378 332 C 378 394 222 394 222 332 Z", 0xFFDCFCE7.toInt(), false, null, 0.0f),
    ),
    under34 = listOf(
        A("M 244 332 C 244 272 400 272 400 332 C 400 394 244 394 244 332 Z", 0xFFDCFCE7.toInt(), false, null, 0.0f),
    ),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = -2.0f, mouthY = 32.0f, eyeSpread = 1.06f, crownY = 96.0f,
    shoulderY = 0.0f, shoulderX = 20.0f, hipY = 0.0f, hipSpread = 16.0f,
    arms = true, legs = true,
)

private val CHICKEN = CharacterPreset(
    color = 0xFFFEF08AL,
    torsoFront = "M 300 94 C 364 94 404 146 418 228 C 434 320 434 394 396 428 C 366 448 334 450 300 450 C 266 450 234 448 204 428 C 166 394 166 320 182 228 C 196 146 236 94 300 94 Z",
    torso34 = "M 294 96 C 364 96 412 146 430 228 C 448 320 438 394 400 428 C 368 448 334 450 294 450 C 254 450 218 446 196 422 C 164 386 168 318 186 228 C 204 146 238 96 294 96 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = listOf(
        A("M 258 98 C 248 56 286 50 292 78 C 302 36 338 42 332 82 C 356 64 374 86 352 104 Z", 0xFFEF4444.toInt(), true, null, 0.0f),
    ),
    accent34 = listOf(
        A("M 252 100 C 244 58 282 50 288 78 C 298 36 336 42 332 82 C 356 64 376 86 352 104 Z", 0xFFEF4444.toInt(), true, null, 0.0f),
    ),
    eyeY = 22.0f, mouthY = 22.0f, eyeSpread = 0.9f, crownY = 98.0f,
    shoulderY = 16.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val EGG = CharacterPreset(
    color = 0xFFFEF9EFL,
    torsoFront = "M 300 64 C 356 64 416 144 432 258 C 448 370 402 448 300 448 C 198 448 152 370 168 258 C 184 144 244 64 300 64 Z",
    torso34 = "M 294 66 C 356 66 422 146 440 258 C 456 370 404 448 296 448 C 194 448 156 370 172 258 C 188 146 238 66 294 66 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 42.0f, mouthY = 44.0f, eyeSpread = 0.96f, crownY = 92.0f,
    shoulderY = 16.0f, shoulderX = 16.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val POTATO = CharacterPreset(
    color = 0xFFE5B869L,
    torsoFront = "M 290 78 C 368 70 436 128 430 218 C 424 294 452 362 414 412 C 378 456 266 456 206 422 C 154 392 152 320 168 244 C 182 174 206 86 290 78 Z",
    torso34 = "M 284 80 C 372 72 442 132 438 220 C 434 294 456 362 418 412 C 380 456 268 456 208 422 C 158 392 158 320 174 246 C 188 176 206 88 284 80 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = listOf(
        A("M 218 292 C 218 280 236 280 236 292 C 236 304 218 304 218 292 Z", 0xFFB88743.toInt(), false, null, 0.0f),
        A("M 378 336 C 378 326 392 326 392 336 C 392 346 378 346 378 336 Z", 0xFFB88743.toInt(), false, null, 0.0f),
        A("M 252 382 C 252 374 264 374 264 382 C 264 390 252 390 252 382 Z", 0xFFB88743.toInt(), false, null, 0.0f),
    ),
    under34 = listOf(
        A("M 226 296 C 226 284 244 284 244 296 C 244 308 226 308 226 296 Z", 0xFFB88743.toInt(), false, null, 0.0f),
        A("M 388 338 C 388 328 402 328 402 338 C 402 348 388 348 388 338 Z", 0xFFB88743.toInt(), false, null, 0.0f),
    ),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 32.0f, mouthY = 34.0f, eyeSpread = 1.0f, crownY = 96.0f,
    shoulderY = 16.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val TOFU = CharacterPreset(
    color = 0xFFFEF3C7L,
    torsoFront = "M 204 128 L 396 128 Q 430 128 436 162 L 452 392 Q 456 436 412 438 L 188 438 Q 144 436 148 392 L 164 162 Q 170 128 204 128 Z",
    torso34 = "M 206 130 L 404 130 Q 438 130 444 164 L 460 392 Q 464 436 418 438 L 194 438 Q 152 436 156 392 L 172 164 Q 176 130 206 130 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = listOf(
        A("M 192 344 C 192 334 206 334 206 344 C 206 354 192 354 192 344 Z", 0xFFF59E0B.toInt(), false, null, 0.0f),
        A("M 390 296 C 390 286 404 286 404 296 C 404 306 390 306 390 296 Z", 0xFFF59E0B.toInt(), false, null, 0.0f),
    ),
    under34 = listOf(
        A("M 204 344 C 204 334 218 334 218 344 C 218 354 204 354 204 344 Z", 0xFFF59E0B.toInt(), false, null, 0.0f),
        A("M 402 296 C 402 286 416 286 416 296 C 416 306 402 306 402 296 Z", 0xFFF59E0B.toInt(), false, null, 0.0f),
    ),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 72.0f, mouthY = 74.0f, eyeSpread = 1.04f, crownY = 138.0f,
    shoulderY = 28.0f, shoulderX = 20.0f, hipY = 0.0f, hipSpread = 16.0f,
    arms = true, legs = true,
)

private val MUSHROOM = CharacterPreset(
    color = 0xFFFEF3E2L,
    torsoFront = "M 218 188 L 382 188 C 396 292 414 374 396 420 C 378 446 342 448 300 448 C 258 448 222 446 204 420 C 186 374 204 292 218 188 Z",
    torso34 = "M 222 188 L 388 188 C 404 292 418 374 398 420 C 378 446 340 448 296 448 C 252 448 218 444 202 418 C 188 372 206 292 222 188 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = listOf(
        A("M 118 206 C 118 82 204 44 300 44 C 396 44 482 82 482 206 Q 300 228 118 206 Z", 0xFFEF4444.toInt(), true, null, 0.0f),
        A("M 192 146 C 192 114 238 114 238 146 C 238 178 192 178 192 146 Z", 0xFFFFF7ED.toInt(), false, null, 0.0f),
        A("M 284 96 C 284 68 334 68 334 96 C 334 124 284 124 284 96 Z", 0xFFFFF7ED.toInt(), false, null, 0.0f),
        A("M 378 148 C 378 122 422 122 422 148 C 422 174 378 174 378 148 Z", 0xFFFFF7ED.toInt(), false, null, 0.0f),
    ),
    under34 = listOf(
        A("M 122 206 C 122 82 210 44 304 44 C 402 44 486 82 486 206 Q 306 228 122 206 Z", 0xFFEF4444.toInt(), true, null, 0.0f),
        A("M 188 148 C 188 116 234 116 234 148 C 234 180 188 180 188 148 Z", 0xFFFFF7ED.toInt(), false, null, 0.0f),
        A("M 294 94 C 294 66 344 66 344 94 C 344 122 294 122 294 94 Z", 0xFFFFF7ED.toInt(), false, null, 0.0f),
        A("M 392 148 C 392 124 434 124 434 148 C 434 172 392 172 392 148 Z", 0xFFFFF7ED.toInt(), false, null, 0.0f),
    ),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 132.0f, mouthY = 132.0f, eyeSpread = 0.9f, crownY = 64.0f,
    shoulderY = 22.0f, shoulderX = -8.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val APPLE = CharacterPreset(
    color = 0xFFEF4444L,
    torsoFront = "M 300 124 C 350 96 452 120 456 254 C 460 374 398 446 332 444 Q 300 434 268 444 C 202 446 140 374 144 254 C 148 120 250 96 300 124 Z",
    torso34 = "M 294 126 C 348 96 454 122 460 254 C 464 374 402 446 332 444 Q 296 434 264 444 C 198 446 142 374 146 254 C 150 122 246 96 294 126 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = listOf(
        A("M 300 124 Q 296 76 312 52", null, false, 0xFF78350F.toInt(), 10.0f),
        A("M 306 94 C 338 56 392 64 374 102 C 348 118 320 112 306 94 Z", 0xFF22C55E.toInt(), true, null, 0.0f),
    ),
    accent34 = listOf(
        A("M 294 126 Q 292 78 308 52", null, false, 0xFF78350F.toInt(), 10.0f),
        A("M 302 96 C 336 58 390 66 372 104 C 346 120 318 114 302 96 Z", 0xFF22C55E.toInt(), true, null, 0.0f),
    ),
    eyeY = 54.0f, mouthY = 56.0f, eyeSpread = 1.06f, crownY = 118.0f,
    shoulderY = 18.0f, shoulderX = 28.0f, hipY = 0.0f, hipSpread = 14.0f,
    arms = true, legs = true,
)

private val GHOST = CharacterPreset(
    color = 0xFFE2F5F0L,
    torsoFront = "M 300 72 C 388 72 442 138 442 250 L 442 468 Q 414 494 386 468 Q 358 494 330 468 Q 300 494 270 468 Q 242 494 214 468 Q 186 494 158 468 L 158 250 C 158 138 212 72 300 72 Z",
    torso34 = "M 294 74 C 388 74 446 140 448 250 L 448 468 Q 420 494 392 468 Q 362 494 332 468 Q 300 494 270 468 Q 240 494 210 468 Q 182 494 156 468 L 156 250 C 156 140 208 74 294 74 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 32.0f, mouthY = 36.0f, eyeSpread = 1.0f, crownY = 88.0f,
    shoulderY = 0.0f, shoulderX = 20.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = false,
)

private val POCONG = CharacterPreset(
    color = 0xFFF5F5F0L,
    torsoFront = "M 300 94 C 362 94 394 142 394 214 C 394 298 386 388 370 456 Q 300 482 230 456 C 214 388 206 298 206 214 C 206 142 238 94 300 94 Z",
    torso34 = "M 294 96 C 360 96 398 142 400 214 C 402 298 392 388 374 456 Q 300 482 228 456 C 212 388 204 298 208 214 C 212 142 238 96 294 96 Z",
    extraFront = listOf(
        "M 284 102 C 254 44 278 24 300 58 C 322 24 346 44 316 102 Z",
    ),
    extra34 = listOf(
        "M 278 104 C 248 46 274 26 296 60 C 318 26 344 46 314 104 Z",
    ),
    underFront = listOf(
        A("M 212 284 Q 300 296 388 284", null, false, 0xFFA8A29E.toInt(), 8.0f),
        A("M 222 414 Q 300 424 378 414", null, false, 0xFFA8A29E.toInt(), 8.0f),
        A("M 280 96 L 320 96", null, false, 0xFFA8A29E.toInt(), 9.0f),
    ),
    under34 = listOf(
        A("M 214 284 Q 304 296 394 284", null, false, 0xFFA8A29E.toInt(), 8.0f),
        A("M 224 414 Q 302 424 380 414", null, false, 0xFFA8A29E.toInt(), 8.0f),
        A("M 274 98 L 316 98", null, false, 0xFFA8A29E.toInt(), 9.0f),
    ),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 32.0f, mouthY = 32.0f, eyeSpread = 0.84f, crownY = 102.0f,
    shoulderY = 0.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = false, legs = false,
)

private val DEVIL = CharacterPreset(
    color = 0xFFDC2626L,
    torsoFront = "M 300 72 C 378 72 424 120 426 205 C 429 294 438 358 410 402 C 384 440 344 448 300 448 C 254 448 214 438 188 400 C 160 356 171 292 174 205 C 176 122 222 72 300 72 Z",
    torso34 = "M 294 74 C 376 74 434 118 442 204 C 450 288 442 356 410 402 C 380 442 338 448 294 448 C 244 448 202 436 184 396 C 164 352 172 288 184 206 C 194 126 230 74 294 74 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = listOf(
        A("M 204 120 C 170 92 162 42 186 24 C 192 52 214 78 242 94 Z", 0xFFFEF3C7.toInt(), true, null, 0.0f),
        A("M 396 120 C 430 92 438 42 414 24 C 408 52 386 78 358 94 Z", 0xFFFEF3C7.toInt(), true, null, 0.0f),
    ),
    accent34 = listOf(
        A("M 358 96 C 386 76 410 50 416 28 C 436 46 430 92 402 118 Z", 0xFFFEF3C7.toInt(), true, null, 0.0f),
        A("M 208 122 C 174 94 166 42 190 24 C 196 52 218 78 248 94 Z", 0xFFFEF3C7.toInt(), true, null, 0.0f),
    ),
    eyeY = 0.0f, mouthY = 0.0f, eyeSpread = 1.0f, crownY = 88.0f,
    shoulderY = 0.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val ANGEL = CharacterPreset(
    color = 0xFFBAE6FDL,
    torsoFront = "M 300 72 C 378 72 424 120 426 205 C 429 294 438 358 410 402 C 384 440 344 448 300 448 C 254 448 214 438 188 400 C 160 356 171 292 174 205 C 176 122 222 72 300 72 Z",
    torso34 = "M 294 74 C 376 74 434 118 442 204 C 450 288 442 356 410 402 C 380 442 338 448 294 448 C 244 448 202 436 184 396 C 164 352 172 288 184 206 C 194 126 230 74 294 74 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = listOf(
        A("M 218 52 C 218 28 382 28 382 52 C 382 76 218 76 218 52 Z", null, false, 0xFFFACC15.toInt(), 14.0f),
        A("M 176 276 C 118 228 84 252 106 300 C 122 332 154 340 176 322 Z", 0xFFFFFFFF.toInt(), true, null, 0.0f),
        A("M 424 276 C 482 228 516 252 494 300 C 478 332 446 340 424 322 Z", 0xFFFFFFFF.toInt(), true, null, 0.0f),
    ),
    accent34 = listOf(
        A("M 216 52 C 216 28 380 28 380 52 C 380 76 216 76 216 52 Z", null, false, 0xFFFACC15.toInt(), 14.0f),
        A("M 186 278 C 126 226 92 250 112 300 C 128 334 162 340 184 322 Z", 0xFFFFFFFF.toInt(), true, null, 0.0f),
    ),
    eyeY = 0.0f, mouthY = 0.0f, eyeSpread = 1.0f, crownY = 88.0f,
    shoulderY = 0.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val ROBOT = CharacterPreset(
    color = 0xFF94A3B8L,
    torsoFront = "M 192 98 L 408 98 Q 428 98 428 118 L 428 242 Q 428 262 408 262 L 352 262 L 352 282 L 406 282 Q 424 282 424 302 L 424 418 Q 424 438 402 438 L 198 438 Q 176 438 176 418 L 176 302 Q 176 282 194 282 L 248 282 L 248 262 L 192 262 Q 172 262 172 242 L 172 118 Q 172 98 192 98 Z",
    torso34 = "M 196 100 L 414 100 Q 434 100 434 120 L 436 242 Q 436 262 414 262 L 358 262 L 358 282 L 412 282 Q 430 282 430 302 L 430 418 Q 430 438 408 438 L 204 438 Q 182 438 182 418 L 180 302 Q 180 282 198 282 L 254 282 L 254 262 L 196 262 Q 176 262 176 242 L 176 120 Q 176 100 196 100 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = listOf(
        A("M 300 98 L 300 50", null, false, 0xFF161618.toInt(), 9.0f),
        A("M 282 44 C 282 22 318 22 318 44 C 318 66 282 66 282 44 Z", 0xFFEF4444.toInt(), true, null, 0.0f),
        A("M 232 322 L 368 322 L 368 392 L 232 392 Z", 0xFF1E293B.toInt(), true, null, 0.0f),
        A("M 252 356 C 252 340 278 340 278 356 C 278 372 252 372 252 356 Z", 0xFF38BDF8.toInt(), false, null, 0.0f),
        A("M 294 356 C 294 340 320 340 320 356 C 320 372 294 372 294 356 Z", 0xFF4ADE80.toInt(), false, null, 0.0f),
        A("M 336 356 C 336 340 354 340 354 356 C 354 372 336 372 336 356 Z", 0xFFFACC15.toInt(), false, null, 0.0f),
    ),
    accent34 = listOf(
        A("M 302 100 L 302 52", null, false, 0xFF161618.toInt(), 9.0f),
        A("M 284 44 C 284 22 320 22 320 44 C 320 66 284 66 284 44 Z", 0xFFEF4444.toInt(), true, null, 0.0f),
        A("M 244 322 L 382 322 L 382 392 L 244 392 Z", 0xFF1E293B.toInt(), true, null, 0.0f),
        A("M 264 356 C 264 340 290 340 290 356 C 290 372 264 372 264 356 Z", 0xFF38BDF8.toInt(), false, null, 0.0f),
        A("M 306 356 C 306 340 332 340 332 356 C 332 372 306 372 306 356 Z", 0xFF4ADE80.toInt(), false, null, 0.0f),
        A("M 348 356 C 348 340 366 340 366 356 C 366 372 348 372 348 356 Z", 0xFFFACC15.toInt(), false, null, 0.0f),
    ),
    eyeY = 22.0f, mouthY = 24.0f, eyeSpread = 1.0f, crownY = 102.0f,
    shoulderY = 24.0f, shoulderX = 0.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val TVHEAD = CharacterPreset(
    color = 0xFF64748BL,
    torsoFront = "M 156 88 L 444 88 Q 466 88 466 112 L 466 266 Q 466 290 444 290 L 384 290 L 392 418 Q 394 442 368 442 L 232 442 Q 206 442 208 418 L 216 290 L 156 290 Q 134 290 134 266 L 134 112 Q 134 88 156 88 Z",
    torso34 = "M 158 90 L 448 90 Q 470 90 470 114 L 470 266 Q 470 290 448 290 L 388 290 L 394 418 Q 396 442 370 442 L 236 442 Q 210 442 212 418 L 218 290 L 158 290 Q 136 290 136 266 L 136 114 Q 136 90 158 90 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = listOf(
        A("M 164 116 L 406 116 Q 418 116 418 128 L 418 250 Q 418 262 406 262 L 164 262 Q 152 262 152 250 L 152 128 Q 152 116 164 116 Z", 0xFFE0F2FE.toInt(), true, null, 0.0f),
        A("M 432 146 C 432 132 454 132 454 146 C 454 160 432 160 432 146 Z", 0xFF334155.toInt(), false, null, 0.0f),
        A("M 432 184 C 432 170 454 170 454 184 C 454 198 432 198 432 184 Z", 0xFF334155.toInt(), false, null, 0.0f),
    ),
    under34 = listOf(
        A("M 176 118 L 416 118 Q 428 118 428 130 L 428 250 Q 428 262 416 262 L 176 262 Q 164 262 164 250 L 164 130 Q 164 118 176 118 Z", 0xFFE0F2FE.toInt(), true, null, 0.0f),
        A("M 440 146 C 440 132 460 132 460 146 C 460 160 440 160 440 146 Z", 0xFF334155.toInt(), false, null, 0.0f),
        A("M 440 184 C 440 170 460 170 460 184 C 460 198 440 198 440 184 Z", 0xFF334155.toInt(), false, null, 0.0f),
    ),
    accentFront = listOf(
        A("M 282 88 L 214 26", null, false, 0xFF161618.toInt(), 9.0f),
        A("M 318 88 L 386 26", null, false, 0xFF161618.toInt(), 9.0f),
    ),
    accent34 = listOf(
        A("M 284 90 L 218 28", null, false, 0xFF161618.toInt(), 9.0f),
        A("M 320 90 L 388 28", null, false, 0xFF161618.toInt(), 9.0f),
    ),
    eyeY = 36.0f, mouthY = 38.0f, eyeSpread = 1.06f, crownY = 96.0f,
    shoulderY = 42.0f, shoulderX = -12.0f, hipY = 0.0f, hipSpread = -10.0f,
    arms = true, legs = true,
)

private val CACTUS = CharacterPreset(
    color = 0xFF10B981L,
    torsoFront = "M 300 72 C 362 72 396 120 396 188 L 396 420 Q 396 446 364 446 L 236 446 Q 204 446 204 420 L 204 188 C 204 120 238 72 300 72 Z",
    torso34 = "M 294 74 C 360 74 398 122 400 188 L 402 420 Q 402 446 366 446 L 238 446 Q 206 446 206 420 L 206 188 C 206 122 238 74 294 74 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = listOf(
        A("M 254 96 L 254 440", null, false, 0xFF047857.toInt(), 6.0f),
        A("M 300 76 L 300 442", null, false, 0xFF047857.toInt(), 6.0f),
        A("M 346 96 L 346 440", null, false, 0xFF047857.toInt(), 6.0f),
    ),
    under34 = listOf(
        A("M 252 96 L 252 440", null, false, 0xFF047857.toInt(), 6.0f),
        A("M 300 78 L 300 442", null, false, 0xFF047857.toInt(), 6.0f),
        A("M 350 96 L 350 440", null, false, 0xFF047857.toInt(), 6.0f),
    ),
    accentFront = listOf(
        A("M 278 62 C 266 36 296 34 300 54 C 304 34 334 36 322 62 C 338 78 308 92 300 74 C 292 92 262 78 278 62 Z", 0xFFF472B6.toInt(), true, null, 0.0f),
        A("M 292 64 C 292 54 308 54 308 64 C 308 74 292 74 292 64 Z", 0xFFFACC15.toInt(), false, null, 0.0f),
    ),
    accent34 = listOf(
        A("M 274 64 C 262 38 292 36 296 56 C 300 36 330 38 318 64 C 334 80 304 94 296 76 C 288 94 258 80 274 64 Z", 0xFFF472B6.toInt(), true, null, 0.0f),
        A("M 288 66 C 288 56 304 56 304 66 C 304 76 288 76 288 66 Z", 0xFFFACC15.toInt(), false, null, 0.0f),
    ),
    eyeY = 36.0f, mouthY = 38.0f, eyeSpread = 0.9f, crownY = 88.0f,
    shoulderY = 0.0f, shoulderX = -12.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val STAR = CharacterPreset(
    color = 0xFFFDE047L,
    torsoFront = "M 300 40 L 352 138 L 464 152 L 384 236 L 408 352 L 300 318 L 192 352 L 216 236 L 136 152 L 248 138 Z",
    torso34 = "M 294 42 L 350 140 L 466 154 L 388 238 L 412 352 L 300 318 L 196 352 L 218 238 L 140 154 L 248 140 Z",
    extraFront = listOf(
        "M 220 264 C 220 240 380 240 380 264 L 380 404 C 380 448 220 448 220 404 Z",
    ),
    extra34 = listOf(
        "M 224 264 C 224 240 384 240 384 264 L 384 404 C 384 448 224 448 224 404 Z",
    ),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 60.0f, mouthY = 60.0f, eyeSpread = 0.92f, crownY = 96.0f,
    shoulderY = 22.0f, shoulderX = -10.0f, hipY = 0.0f, hipSpread = 0.0f,
    arms = true, legs = true,
)

private val CLOUD = CharacterPreset(
    color = 0xFFE0F2FEL,
    torsoFront = "M 192 178 C 142 176 116 226 144 268 C 122 308 148 364 196 368 C 204 416 254 442 300 422 C 346 442 396 416 404 368 C 452 364 478 308 456 268 C 484 226 458 176 408 178 C 398 112 336 90 300 120 C 264 90 202 112 192 178 Z",
    torso34 = "M 194 180 C 144 178 120 228 146 268 C 126 308 152 364 200 368 C 208 416 258 442 304 422 C 350 442 400 416 408 368 C 456 364 480 308 458 268 C 486 228 460 178 410 180 C 400 112 338 92 302 122 C 266 92 204 112 194 180 Z",
    extraFront = emptyList(),
    extra34 = emptyList(),
    underFront = emptyList(),
    under34 = emptyList(),
    accentFront = emptyList(),
    accent34 = emptyList(),
    eyeY = 94.0f, mouthY = 94.0f, eyeSpread = 1.04f, crownY = 126.0f,
    shoulderY = 22.0f, shoulderX = 30.0f, hipY = 0.0f, hipSpread = 10.0f,
    arms = true, legs = true,
)

/** Null untuk Klasik (dan Alien lama), yang digambar oleh RigGeometry. */
internal fun presetFor(style: BodyStyle): CharacterPreset? = when (style) {
    BodyStyle.CLASSIC, BodyStyle.ALIEN -> null
    BodyStyle.ROUND -> ROUND
    BodyStyle.TALL -> TALL
    BodyStyle.SHORT -> SHORT
    BodyStyle.BOXHEAD -> BOXHEAD
    BodyStyle.SPIKY -> SPIKY
    BodyStyle.CURLY -> CURLY
    BodyStyle.BOB -> BOB
    BodyStyle.BUN -> BUN
    BodyStyle.BALD_TUFT -> BALD_TUFT
    BodyStyle.CAT -> CAT
    BodyStyle.BUNNY -> BUNNY
    BodyStyle.BEAR -> BEAR
    BodyStyle.FROG -> FROG
    BodyStyle.CHICKEN -> CHICKEN
    BodyStyle.EGG -> EGG
    BodyStyle.POTATO -> POTATO
    BodyStyle.TOFU -> TOFU
    BodyStyle.MUSHROOM -> MUSHROOM
    BodyStyle.APPLE -> APPLE
    BodyStyle.GHOST -> GHOST
    BodyStyle.POCONG -> POCONG
    BodyStyle.DEVIL -> DEVIL
    BodyStyle.ANGEL -> ANGEL
    BodyStyle.ROBOT -> ROBOT
    BodyStyle.TVHEAD -> TVHEAD
    BodyStyle.CACTUS -> CACTUS
    BodyStyle.STAR -> STAR
    BodyStyle.CLOUD -> CLOUD
}
