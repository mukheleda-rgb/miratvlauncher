package com.mokhalad.miratvlauncher.ui

import android.view.KeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.MainViewModel
import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.theme.MiraPalette
import kotlinx.coroutines.delay

/** Physical D-pad left/right honor RTL. The original order is never touched until confirmation. */
fun reorderTarget(index: Int, count: Int, columns: Int, key: Int, rtl: Boolean): Int {
    if (count<=0 || index !in 0 until count) return index
    val cols=columns.coerceAtLeast(1)
    val delta=when(key){
        KeyEvent.KEYCODE_DPAD_LEFT -> if(rtl)1 else -1
        KeyEvent.KEYCODE_DPAD_RIGHT -> if(rtl)-1 else 1
        KeyEvent.KEYCODE_DPAD_UP -> -cols
        KeyEvent.KEYCODE_DPAD_DOWN -> cols
        else -> 0
    }
    val target=(index+delta).coerceIn(0,count-1)
    if (kotlin.math.abs(delta)==1 && cols>1 && target/cols != index/cols &&
        (key==KeyEvent.KEYCODE_DPAD_LEFT || key==KeyEvent.KEYCODE_DPAD_RIGHT)) return index
    if (cols==1 && (key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT)) return index
    return target
}
fun moveItem(order: List<String>, from: Int, to: Int): List<String> {
    if (from !in order.indices || to !in order.indices || from==to) return order
    return order.toMutableList().apply { add(to,removeAt(from)) }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ReorderAppsDialog(apps: List<InstalledTvApp>, selectedId: String, settings:MiraSettings,palette:MiraPalette,ar:Boolean,
    viewModel:MainViewModel,onCancel:()->Unit,onCommit:(List<String>)->Unit){
    var order by remember(selectedId){mutableStateOf(apps.map{it.packageName})}
    val selected=order.indexOf(selectedId)
    val byId=remember(apps){apps.associateBy{it.packageName}}
    if(selected<0){LaunchedEffect(Unit){onCancel()};return}
    val focus=remember{FocusRequester()}
    val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl
    val state=rememberLazyGridState()
    var confirmDown by remember{mutableStateOf(false)}
    Dialog(onDismissRequest=onCancel, properties=DialogProperties(usePlatformDefaultWidth=false)){
        BoxWithConstraints(Modifier.fillMaxSize().background(palette.background.copy(alpha=.97f)).padding(22.dp)){
            val homeWidth = if(settings.widgetsEnabled && settings.visibleWidgets.isNotEmpty())
                (maxWidth.value - 16f) * (1f - settings.widgetWidthPercent/100f) else maxWidth.value
            val cols=homeColumns(settings.layoutStyle,settings.gridColumns,homeWidth)
            fun move(key:Int) {
                val from=order.indexOf(selectedId)
                order=moveItem(order,from,reorderTarget(from,order.size,cols,key,rtl))
            }
            LaunchedEffect(Unit){delay(120);runCatching{focus.requestFocus()}}
            LaunchedEffect(selected){
                if(state.layoutInfo.visibleItemsInfo.none{it.index==selected}) state.scrollToItem(selected)
            }
            Column(Modifier.fillMaxSize().focusRequester(focus).onPreviewKeyEvent{event->
                val e=event.nativeKeyEvent
                when(e.keyCode){
                    KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if(e.action==KeyEvent.ACTION_DOWN)move(e.keyCode)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_NUMPAD_ENTER,KeyEvent.KEYCODE_BUTTON_A -> {
                        if(e.action==KeyEvent.ACTION_DOWN)confirmDown=true
                        else if(e.action==KeyEvent.ACTION_UP){
                            if(confirmDown&&!e.isCanceled)onCommit(order)
                            confirmDown=false
                        }
                        true
                    }
                    else->false
                }
            }.focusable(),verticalArrangement=Arrangement.spacedBy(12.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                    Icon(Icons.Default.OpenWith,null,tint=palette.primary)
                    Text(if(ar)"تحريك: ${byId[selectedId]?.label.orEmpty()}" else "Moving: ${byId[selectedId]?.label.orEmpty()}",color=palette.textPrimary,fontSize=21.sp,modifier=Modifier.weight(1f))
                    Text(if(ar)"الأسهم للتحريك · OK للحفظ · رجوع للإلغاء" else "Arrows move · OK saves · Back cancels",color=palette.textSecondary,fontSize=12.sp)
                }
                LazyVerticalGrid(columns=GridCells.Fixed(cols),state=state,modifier=Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement=Arrangement.spacedBy(15.dp),horizontalArrangement=Arrangement.spacedBy(15.dp),contentPadding=PaddingValues(12.dp)){
                    items(order,key={it}){id->
                        val app=byId[id]
                        if(app!=null){
                            val active=id==selectedId
                            val scale by animateFloatAsState(if(active)1.065f else 1f,label="picked-app")
                            val alpha by animateFloatAsState(if(active)1f else .56f,label="other-app")
                            val shape=RoundedCornerShape(settings.cardCornerRadiusDp.dp)
                            Box(Modifier.animateItem().zIndex(if(active)1f else 0f).fillMaxWidth()
                                .height(if(settings.layoutStyle==AppLayoutStyle.LIST)60.dp else if(settings.layoutStyle==AppLayoutStyle.GRID)94.dp else settings.cardHeightDp.dp)
                                .graphicsLayer{scaleX=scale;scaleY=scale;this.alpha=alpha}
                                .background(if(settings.showAppCardBackground) palette.surface.copy(alpha=settings.cardOpacity) else androidx.compose.ui.graphics.Color.Transparent,shape)
                                .border(if(active)3.dp else 1.dp,if(active)palette.primary else palette.surfaceElevated,shape)
                                .clickable{if(!active)order=moveItem(order,order.indexOf(selectedId),order.indexOf(id))}){
                                AppTileContent(app,settings,palette,viewModel,settings.layoutStyle==AppLayoutStyle.GRID,settings.layoutStyle==AppLayoutStyle.LIST)
                            }
                        }
                    }
                }
                // Touch support: the remote can confirm with OK and cancel with Back.
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(if(ar)"الموقع ${selected+1}/${order.size}" else "Position ${selected+1}/${order.size}",color=palette.primary,modifier=Modifier.weight(1f))
                    Button(onClick=onCancel){Text(if(ar)"إلغاء" else "Cancel")}
                    Button(onClick={onCommit(order)}){Text(if(ar)"حفظ" else "Save")}
                }
            }
        }
    }
}
