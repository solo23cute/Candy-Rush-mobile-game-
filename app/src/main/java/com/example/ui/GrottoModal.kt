package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CompanionInstance
import com.example.data.CompanionPuffles
import com.example.data.PuffleGlitch

private fun opaqueColor(rgb: Int): Color = Color((0xFF000000L or (rgb.toLong() and 0xFFFFFFL)))

private fun stageLabel(instance: CompanionInstance): String = when {
    instance.mastered -> "Mastered ✦"
    PuffleGlitch.isYoung(instance.friendship) -> "Young · friendship ${instance.friendship}/${PuffleGlitch.MAX_FRIENDSHIP}"
    PuffleGlitch.isFullyRaised(instance.friendship) -> "Fully raised · friendship ${instance.friendship}/${PuffleGlitch.MAX_FRIENDSHIP}"
    else -> "Raising · friendship ${instance.friendship}/${PuffleGlitch.MAX_FRIENDSHIP}"
}

/**
 * The candy-static grotto: the playable home of the Puffle Glitch.
 *
 * Shows every owned companion as its own individual copy with separate
 * friendship progress, lets the player pick one young copy and one
 * fully-raised copy of the same companion and sing the Static Duet with
 * them (both come out Mastered, the pet-book stamp is recorded and the
 * Mastered Sparkle treats land), and offers second-copy bonding for
 * already-owned companions so a duet pair can always be assembled.
 */
@Composable
fun GrottoOverlay(
    uiState: CandyUiState,
    onClose: () -> Unit,
    onBondCopy: (String) -> Unit,
    onPerformDuet: (youngInstanceId: String, raisedInstanceId: String) -> Unit
) {
    BackHandler { onClose() }

    val save = uiState.save
    val instances = save.companionInstances
    var youngPick by remember { mutableStateOf<String?>(null) }
    var raisedPick by remember { mutableStateOf<String?>(null) }

    // Drop picks that a duet (or a save reload) made stale.
    LaunchedEffect(instances) {
        if (instances.none { it.instanceId == youngPick }) youngPick = null
        if (instances.none { it.instanceId == raisedPick }) raisedPick = null
    }

    val youngInstance = instances.firstOrNull { it.instanceId == youngPick }
    val raisedInstance = instances.firstOrNull { it.instanceId == raisedPick }
    val pairReady = youngInstance != null && raisedInstance != null &&
        PuffleGlitch.canDuet(youngInstance, raisedInstance)

    val ownedCompanionPets = CompanionPuffles.PETS.filter { pet ->
        pet.id in save.pets && pet.id != CompanionPuffles.MASTERED_DRIPPLE_PET_ID
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x990A1228))
            .clickable(onClick = onClose)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        CandyModalFrame(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .heightIn(max = 720.dp)
                .clickable(enabled = false) {},
            title = "Candy-Static Grotto",
            innerPadding = 8.dp
        ) {
            Box(modifier = Modifier.padding(16.dp)) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x24FFFFFF))
                                .border(2.5.dp, Color.White, RoundedCornerShape(12.dp))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "◆ ${save.gems}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                        Spacer(Modifier.size(48.dp))
                    }

                    Text(
                        PuffleGlitch.hintFor(instances),
                        color = Color(0xFFE8D8FF),
                        fontSize = 13.sp
                    )
                    Text(
                        "Tap a young copy and a fully-raised copy of the same Puffle, then sing the Static Duet. Both come out Mastered — the grotto never takes a Puffle and never costs anything.",
                        color = Color(0xFFBFA8E8),
                        fontSize = 12.sp
                    )

                    Text(
                        "Your companions",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    if (instances.isEmpty()) {
                        Text(
                            "No companions bonded yet. Adopt a Companion Puffle in the Pets tab — it arrives as a young copy.",
                            color = Color(0xFFBFA8E8),
                            fontSize = 12.sp
                        )
                    } else {
                        instances
                            .groupBy { it.companionKey }
                            .toSortedMap()
                            .forEach { (key, copies) ->
                                val pet = CompanionPuffles.petByKey(key)
                                Text(
                                    pet?.name ?: key,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                copies.forEach { instance ->
                                    val selected = instance.instanceId == youngPick ||
                                        instance.instanceId == raisedPick
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (selected) Color(0xFF5A2A8A) else Color(0x24FFFFFF)
                                            )
                                            .border(
                                                2.dp,
                                                if (selected) Color(0xFFFFD23F) else Color.Transparent,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable(enabled = !instance.mastered) {
                                                when {
                                                    PuffleGlitch.isYoung(instance.friendship) ->
                                                        youngPick =
                                                            if (youngPick == instance.instanceId) null
                                                            else instance.instanceId
                                                    PuffleGlitch.isFullyRaised(instance.friendship) ->
                                                        raisedPick =
                                                            if (raisedPick == instance.instanceId) null
                                                            else instance.instanceId
                                                }
                                            }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(opaqueColor(pet?.color ?: 0x888888)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(15.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(opaqueColor(pet?.accent ?: 0xCCCCCC))
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                stageLabel(instance),
                                                color = Color.White,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                when {
                                                    instance.mastered -> "This copy has already sung its duet."
                                                    PuffleGlitch.isYoung(instance.friendship) ->
                                                        "Tap to pick as the young singer."
                                                    PuffleGlitch.isFullyRaised(instance.friendship) ->
                                                        "Tap to pick as the raised singer."
                                                    else -> "Play runs with this companion equipped to raise it."
                                                },
                                                color = Color(0xFFBFA8E8),
                                                fontSize = 11.sp
                                            )
                                        }
                                        if (selected) {
                                            Text("✦", color = Color(0xFFFFD23F), fontSize = 18.sp)
                                        }
                                    }
                                }
                            }
                    }

                    Surface(
                        onClick = {
                            if (pairReady) {
                                onPerformDuet(youngInstance!!.instanceId, raisedInstance!!.instanceId)
                                youngPick = null
                                raisedPick = null
                            }
                        },
                        enabled = pairReady,
                        shape = RoundedCornerShape(14.dp),
                        color = if (pairReady) Color(0xFFE8A417) else Color(0x33555555),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            when {
                                pairReady -> "Sing the Static Duet ✦"
                                youngInstance != null && raisedInstance != null ->
                                    "Those two can't duet — same Puffle, one young, one raised."
                                else -> "Pick a young copy and a raised copy to duet"
                            },
                            color = if (pairReady) Color(0xFF3A2400) else Color(0xFF999999),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Bond another copy",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        "A duet needs two copies of the same Puffle. Bond a fresh young copy of any companion you already own, for its usual shop price in gems — never real money.",
                        color = Color(0xFFBFA8E8),
                        fontSize = 12.sp
                    )
                    if (ownedCompanionPets.isEmpty()) {
                        Text(
                            "No companions owned yet — adopt one in the Pets tab first.",
                            color = Color(0xFFBFA8E8),
                            fontSize = 12.sp
                        )
                    } else {
                        ownedCompanionPets.forEach { pet ->
                            val key = pet.bookId.removePrefix("companion_")
                            val copies = instances.count { it.companionKey == key }
                            val affordable = save.gems >= pet.price
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pet.name, color = Color.White, fontSize = 13.sp)
                                    Text(
                                        "$copies ${if (copies == 1) "copy" else "copies"} bonded",
                                        color = Color(0xFFBFA8E8),
                                        fontSize = 11.sp
                                    )
                                }
                                Surface(
                                    onClick = { onBondCopy(key) },
                                    enabled = affordable,
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (affordable) Color(0xFF2A8FE0) else Color(0x33555555)
                                ) {
                                    Text(
                                        "Bond copy · ${pet.price} ◆",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (save.masteredCompanions.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Pet-book stamps",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        save.masteredCompanions.sorted().forEach { key ->
                            Text(
                                "✦ ${PuffleGlitch.masteredStamp(key)}",
                                color = Color(0xFFFFD23F),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
