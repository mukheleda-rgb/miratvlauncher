package com.mokhalad.miratvlauncher.ui

import android.view.KeyEvent
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.onPreviewKeyEvent

/** Same collection stays on screen; edits are only committed on OK. */
data class InlineMove(val section:String,val selectedId:String,val order:List<String>){
    val index:Int get()=order.indexOf(selectedId)
    fun moveTo(target:Int):InlineMove=copy(order=moveItem(order,index,target))
}

fun reorderTarget(index: Int, count: Int, columns: Int, key: Int, rtl: Boolean): Int {
    if (count<=0 || index !in 0 until count) return index
    val cols=columns.coerceAtLeast(1)
    val horizontal=key==KeyEvent.KEYCODE_DPAD_LEFT || key==KeyEvent.KEYCODE_DPAD_RIGHT
    if(cols==1 && horizontal || cols>=count && !horizontal) return index
    val delta=when(key){
        KeyEvent.KEYCODE_DPAD_LEFT -> if(rtl)1 else -1
        KeyEvent.KEYCODE_DPAD_RIGHT -> if(rtl)-1 else 1
        KeyEvent.KEYCODE_DPAD_UP -> -cols
        KeyEvent.KEYCODE_DPAD_DOWN -> cols
        else -> 0
    }
    val next=index+delta
    if(next<0 || next>=count) return index
    if(horizontal && next/cols!=index/cols)return index
    return next
}
fun moveItem(order: List<String>, from: Int, to: Int): List<String> {
    if (from !in order.indices || to !in order.indices || from==to) return order
    return order.toMutableList().apply { add(to,removeAt(from)) }
}

/** A filtered/favorite/folder reorder must not send all other installed apps to the end. */
fun applySubsetOrder(full:List<String>, reordered:List<String>):List<String>{
    val subset=reordered.distinct().filter{it in full}
    val iterator=subset.iterator()
    val members=subset.toSet()
    return full.map{if(it in members && iterator.hasNext())iterator.next()else it}
}

fun Modifier.inlineReorderKeys(draft:InlineMove?,columns:Int,rtl:Boolean,onChange:(InlineMove)->Unit,onCommit:()->Unit):Modifier=composed{
    var confirmDown by remember(draft?.section,draft?.selectedId){mutableStateOf(false)}
    val latest by rememberUpdatedState(draft)
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    this.onPreviewKeyEvent{event->
        val moving=latest ?: return@onPreviewKeyEvent false
        val e=event.nativeKeyEvent
        when(e.keyCode){
            KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_DOWN->{
                if(e.action==KeyEvent.ACTION_DOWN){
                    val target=reorderTarget(moving.index,moving.order.size,columns,e.keyCode,rtl)
                    if(target!=moving.index)change(moving.moveTo(target))
                }
                true
            }
            KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_NUMPAD_ENTER,KeyEvent.KEYCODE_BUTTON_A->{
                if(e.action==KeyEvent.ACTION_DOWN)confirmDown=true
                else if(e.action==KeyEvent.ACTION_UP){
                    if(confirmDown&&!e.isCanceled)commit()
                    confirmDown=false
                }
                true
            }
            else->false
        }
    }
}
