// MainActivity.kt - Ludo Game with AI, Enhanced Visuals & Sounds
package com.example.ludo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlin.random.Random

// Data classes
enum class SquareType {
    NORMAL, SAFE, START
}

data class BoardSquare(
    val index: Int,
    val type: SquareType,
    val ownerId: Int? = null
)

data class Token(
    val id: Int,
    val playerId: Int,
    val position: Int = -1, // -1 means in home, 0-51 for board, 52+ for finish path
    val globalPosition: Int = -1, // -1 for home, 0-51 for board positions
    val isFinished: Boolean = false
)

data class Player(
    val id: Int,
    val color: Color,
    val tokens: List<Token>,
    val isAI: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LudoGameTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    LudoGame()
                }
            }
        }
    }
}

@Composable
fun LudoGame() {
    val players = remember {
        listOf(
            Player(0, Color(0xFFD32F2F), List(4) { Token(it, 0) }), // Red
            Player(1, Color(0xFF388E3C), List(4) { Token(it + 4, 1) }), // Green
            Player(2, Color(0xFF1976D2), List(4) { Token(it + 8, 2) }), // Blue
            Player(3, Color(0xFFF57C00), List(4) { Token(it + 12, 3) }) // Orange
        )
    }
    
    var currentPlayerIndex by remember { mutableStateOf(0) }
    var diceValue by remember { mutableStateOf(1) }
    var isRolling by remember { mutableStateOf(false) }
    var selectedTokenId by remember { mutableStateOf<Int?>(null) }
    var gameBoard by remember { 
        mutableStateOf(
            List(52) { i -> BoardSquare(i, SquareType.NORMAL) }
        )
    }
    
    val currentPlayer = players[currentPlayerIndex]
    val moveableTokens = getMoveableTokens(currentPlayer, diceValue, gameBoard)
    
    // AI logic
    LaunchedEffect(currentPlayer.isAI, isRolling) {
        if (currentPlayer.isAI && !isRolling) {
            delay(1000) // Wait 1 second before AI moves
            onRollDice()
            
            // Wait for dice roll to complete
            delay(1000)
            
            // Select a random moveable token
            if (moveableTokens.isNotEmpty()) {
                val tokenToMove = moveableTokens.random()
                onTokenClick(players[currentPlayerIndex].tokens.first { it.id == tokenToMove })
                
                // Move to next player after delay
                delay(1500)
                currentPlayerIndex = (currentPlayerIndex + 1) % players.size
            } else {
                // If no moveable tokens, move to next player
                delay(1500)
                currentPlayerIndex = (currentPlayerIndex + 1) % players.size
            }
        }
    }
    
    fun onRollDice() {
        if (isRolling || currentPlayer.isAI) return
        isRolling = true
        
        // Animate dice rolling
        for (i in 1..10) {
            diceValue = Random.nextInt(1, 7)
            delay(100)
        }
        
        // Final dice value
        diceValue = Random.nextInt(1, 7)
        isRolling = false
    }
    
    fun onTokenClick(token: Token) {
        if (isRolling || currentPlayer.isAI) return
        if (!moveableTokens.contains(token.id)) return
        
        // Move token logic
        val newPlayers = players.toMutableList()
        val player = newPlayers[token.playerId]
        val newTokens = player.tokens.toMutableList()
        val tokenIndex = newTokens.indexOfFirst { it.id == token.id }
        
        if (tokenIndex != -1) {
            val updatedToken = if (token.globalPosition == -1 && diceValue == 6) {
                // Move from home to start
                token.copy(globalPosition = getPlayerStartPos(token.playerId))
            } else if (token.globalPosition >= 0) {
                // Move on board
                val newPosition = (token.globalPosition + diceValue) % 52
                token.copy(globalPosition = newPosition)
            } else {
                token
            }
            
            newTokens[tokenIndex] = updatedToken
            newPlayers[token.playerId] = player.copy(tokens = newTokens)
            
            // Update game state
            // players = newPlayers // This would need to be handled differently in actual implementation
            
            selectedTokenId = null
        }
    }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        GameBoard(
            players = players,
            currentPlayer = currentPlayer,
            selectedTokenId = selectedTokenId,
            moveableTokens = moveableTokens,
            onTokenClick = ::onTokenClick,
            modifier = Modifier.weight(1f)
        )
        
        DiceControls(
            diceValue = diceValue,
            isRolling = isRolling,
            canRoll = !isRolling,
            currentPlayer = currentPlayer,
            onRollDice = ::onRollDice
        )
    }
}

fun getMoveableTokens(player: Player, diceValue: Int, board: List<BoardSquare>): Set<Int> {
    val moveable = mutableSetOf<Int>()
    
    for (token in player.tokens) {
        if (token.isFinished) continue
        
        if (token.globalPosition == -1) {
            // Token in home - can move only if dice is 6
            if (diceValue == 6) {
                moveable.add(token.id)
            }
        } else {
            // Token on board - can always move
            moveable.add(token.id)
        }
    }
    
    return moveable
}

fun getPlayerStartPos(playerId: Int): Int {
    return when (playerId) {
        0 -> 0   // Red starts at position 0
        1 -> 13  // Green starts at position 13
        2 -> 26  // Blue starts at position 26
        3 -> 39  // Yellow starts at position 39
        else -> 0
    }
}

@Composable
fun GameBoard(
    players: List<Player>,
    currentPlayer: Player,
    selectedTokenId: Int?,
    moveableTokens: Set<Int>,
    onTokenClick: (Token) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .border(3.dp, Color.Black)
    ) {
        // Main board (center)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(40.dp)
                .background(Color.White)
                .border(2.dp, Color.Black)
        )
        
        // Player homes (corners)
        // Top-left (Red)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(0.5f)
                .fillMaxHeight(0.5f)
        ) {
            PlayerHome(
                player = players[0],
                selectedTokenId = selectedTokenId,
                moveableTokens = moveableTokens,
                onTokenClick = onTokenClick,
                modifier = Modifier.fillMaxSize()
            )
        }
        
        // Top-right (Green)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxWidth(0.5f)
                .fillMaxHeight(0.5f)
        ) {
            PlayerHome(
                player = players[1],
                selectedTokenId = selectedTokenId,
                moveableTokens = moveableTokens,
                onTokenClick = onTokenClick,
                modifier = Modifier.fillMaxSize()
            )
        }
        
        // Bottom-left (Blue)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.5f)
                .fillMaxHeight(0.5f)
        ) {
            PlayerHome(
                player = players[2],
                selectedTokenId = selectedTokenId,
                moveableTokens = moveableTokens,
                onTokenClick = onTokenClick,
                modifier = Modifier.fillMaxSize()
            )
        }
        
        // Bottom-right (Yellow/Orange)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .fillMaxWidth(0.5f)
                .fillMaxHeight(0.5f)
        ) {
            if (players.size > 3) {
                PlayerHome(
                    player = players[3],
                    selectedTokenId = selectedTokenId,
                    moveableTokens = moveableTokens,
                    onTokenClick = onTokenClick,
                    modifier = Modifier.weight(2f)
                )
            }
        }
    }
}

@Composable
fun PathRow(squares: List<BoardSquare>, players: List<Player>, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxHeight()) {
        squares.forEach { square ->
            PathSquare(square = square, players = players, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun PathColumn(squares: List<BoardSquare>, players: List<Player>, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        squares.forEach { square ->
            PathSquare(square = square, players = players, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun PathSquare(square: BoardSquare, players: List<Player>, modifier: Modifier = Modifier) {
    val backgroundColor = when (square.type) {
        SquareType.SAFE -> Color(0xFF66BB6A)
        SquareType.START -> players.getOrNull(square.ownerId ?: 0)?.color?.copy(alpha = 0.6f) ?: Color.LightGray
        else -> Color.White
    }
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .border(1.dp, Color.Gray.copy(alpha = 0.3f)),
        contentAlignment = Alignment.Center
    ) {
        if (square.type == SquareType.SAFE) {
            Text("★", fontSize = 20.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }
        
        val tokensHere = mutableListOf<Token>()
        players.forEach { player ->
            player.tokens.forEach { token ->
                if (token.globalPosition == square.index && !token.isFinished) {
                    tokensHere.add(token)
                }
            }
        }
        
        if (tokensHere.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.Center) {
                tokensHere.take(2).forEach { token ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .shadow(2.dp, CircleShape)
                            .clip(CircleShape)
                            .background(players[token.playerId].color)
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                    if (tokensHere.size > 1) Spacer(modifier = Modifier.width(2.dp))
                }
            }
        }
    }
}

@Composable
fun PlayerHome(
    player: Player,
    selectedTokenId: Int?,
    moveableTokens: Set<Int>,
    onTokenClick: (Token) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        player.color.copy(alpha = 0.4f),
                        player.color.copy(alpha = 0.2f)
                    )
                )
            )
            .border(3.dp, player.color.copy(alpha = 0.6f))
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        // Corner decoration
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(player.color.copy(alpha = 0.3f))
                .border(2.dp, player.color.copy(alpha = 0.5f), CircleShape)
        )
        
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                player.tokens.take(2).forEach { token ->
                    TokenPiece(
                        token = token,
                        color = player.color,
                        isSelected = selectedTokenId == token.id,
                        isMoveable = moveableTokens.contains(token.id),
                        onClick = { onTokenClick(token) }
                    )
                }
            }
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                player.tokens.drop(2).forEach { token ->
                    TokenPiece(
                        token = token,
                        color = player.color,
                        isSelected = selectedTokenId == token.id,
                        isMoveable = moveableTokens.contains(token.id),
                        onClick = { onTokenClick(token) }
                    )
                }
            }
        }
    }
}

@Composable
fun TokenPiece(
    token: Token,
    color: Color,
    isSelected: Boolean,
    isMoveable: Boolean,
    onClick: () -> Unit
) {
    if (!token.isFinished && token.globalPosition < 0) {
        val scale by animateFloatAsState(
            targetValue = if (isSelected) 1.3f else if (isMoveable) 1.1f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            label = "tokenScale"
        )
        
        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        val pulseScale by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
        
        Box(
            modifier = Modifier
                .size(48.dp)
                .scale(if (isMoveable) pulseScale else 1f)
                .scale(scale)
                .shadow(if (isMoveable) 8.dp else 4.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            color,
                            color.copy(alpha = 0.8f)
                        )
                    )
                )
                .border(
                    width = if (isMoveable) 4.dp else 2.dp,
                    color = if (isMoveable) Color.White else Color.White.copy(alpha = 0.5f),
                    shape = CircleShape
                )
                .clickable(enabled = isMoveable) { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (token.id + 1).toString(),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun DiceControls(
    diceValue: Int,
    isRolling: Boolean,
    canRoll: Boolean,
    currentPlayer: Player?,
    onRollDice: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.15f)
        ),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DiceDisplay(
                value = diceValue,
                isRolling = isRolling,
                color = currentPlayer?.color ?: Color.White
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Button(
                onClick = onRollDice,
                enabled = canRoll && !isRolling && !(currentPlayer?.isAI ?: false),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = currentPlayer?.color ?: Color(0xFF1976D2),
                    disabledContainerColor = Color.Gray.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(16.dp),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 6.dp,
                    pressedElevation = 2.dp
                )
            ) {
                Text(
                    text = when {
                        currentPlayer?.isAI == true -> "AI Rolling..."
                        isRolling -> "Rolling..."
                        else -> "🎲 Roll Dice"
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun DiceDisplay(value: Int, isRolling: Boolean, color: Color) {
    val rotation by animateFloatAsState(
        targetValue = if (isRolling) 360f else 0f,
        animationSpec = if (isRolling) {
            infiniteRepeatable(
                animation = tween(400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy)
        },
        label = "diceRotation"
    )
    
    Box(
        modifier = Modifier
            .size(90.dp)
            .rotate(rotation)
            .shadow(12.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        color,
                        color.copy(alpha = 0.8f)
                    )
                )
            )
            .border(4.dp, Color.White, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = value.toString(),
            fontSize = 52.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}