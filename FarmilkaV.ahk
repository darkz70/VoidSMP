#Persistent
#SingleInstance Force
SetTitleMatchMode, 2
SetBatchLines, -1

IniFile := A_ScriptDir "\settings.ini"

; =========================================================
; ОСНОВНЫЕ НАСТРОЙКИ
; =========================================================

IniRead, WDelay, %IniFile%, Settings, WDelay, 1950
IniRead, WaitDelay, %IniFile%, Settings, WaitDelay, 11000
IniRead, ClickDelay, %IniFile%, Settings, ClickDelay, 50
IniRead, MouseDown, %IniFile%, Settings, MouseDown, 10

; =========================================================
; КООРДИНАТЫ АВТО ОТКРЫТИЯ КЕЙСОВ
; =========================================================

IniRead, Point1X, %IniFile%, Points, Point1X, 0
IniRead, Point1Y, %IniFile%, Points, Point1Y, 0

IniRead, Point2X, %IniFile%, Points, Point2X, 0
IniRead, Point2Y, %IniFile%, Points, Point2Y, 0

IniRead, Point3X, %IniFile%, Points, Point3X, 0
IniRead, Point3Y, %IniFile%, Points, Point3Y, 0

IniRead, Point4X, %IniFile%, Points, Point4X, 0
IniRead, Point4Y, %IniFile%, Points, Point4Y, 0

IniRead, Point5X, %IniFile%, Points, Point5X, 0
IniRead, Point5Y, %IniFile%, Points, Point5Y, 0

IniRead, Point6X, %IniFile%, Points, Point6X, 0
IniRead, Point6Y, %IniFile%, Points, Point6Y, 0

; =========================================================
; ОТДЕЛЬНЫЕ ЗАДЕРЖКИ ПЕРЕД КАЖДОЙ ТОЧКОЙ
; =========================================================

IniRead, Point1Delay, %IniFile%, Points, Point1Delay, 0
IniRead, Point2Delay, %IniFile%, Points, Point2Delay, 200
IniRead, Point3Delay, %IniFile%, Points, Point3Delay, 200
IniRead, Point4Delay, %IniFile%, Points, Point4Delay, 200
IniRead, Point5Delay, %IniFile%, Points, Point5Delay, 200
IniRead, Point6Delay, %IniFile%, Points, Point6Delay, 200

; Задержка перед новым циклом
IniRead, FiveCycleDelay, %IniFile%, Points, FiveCycleDelay, 1000

; =========================================================
; СОСТОЯНИЯ
; =========================================================

toggle := false
insertToggle := false
fiveClickToggle := false

; =========================================================
; ОКНО
; =========================================================

Gui, Font, s10, Segoe UI

Gui, Add, Tab2, x10 y10 w400 h810 vMainTab, Основные настройки|АВТОКЕЙС

; =========================================================
; ОСНОВНЫЕ НАСТРОЙКИ
; =========================================================

Gui, Tab, 1

Gui, Add, Text, x30 y50 w350 Center, FARMILKA
Gui, Add, Text, x30 y80 w350 Center, Настройки и управление

Gui, Add, GroupBox, x20 y110 w370 h180, Раш арена

Gui, Add, Text, x35 y140 w190, Длительность W (мс):
Gui, Add, Edit, x240 y137 w110 vWDelayInput, %WDelay%

Gui, Add, Text, x35 y175 w190, Ожидание перед O (мс):
Gui, Add, Edit, x240 y172 w110 vWaitDelayInput, %WaitDelay%

Gui, Add, Text, x35 y210 w190, Мышь вниз после J:
Gui, Add, Edit, x240 y207 w110 vMouseDownInput, %MouseDown%

Gui, Add, Text, x35 y240 w320, После второго J задержка 100 мс

Gui, Add, GroupBox, x20 y305 w370 h105, Автокликер

Gui, Add, Text, x35 y335 w190, Интервал клика (мс):
Gui, Add, Edit, x240 y332 w110 vClickDelayInput, %ClickDelay%

Gui, Add, Text, x35 y365 w320, 50 мс = примерно 20 кликов/сек

Gui, Add, GroupBox, x20 y425 w370 h115, Управление

Gui, Add, Text, x35 y455 w330, F6 — Раш арена ВКЛ/ВЫКЛ
Gui, Add, Text, x35 y480 w330, Insert — автокликер ВКЛ/ВЫКЛ
Gui, Add, Text, x35 y505 w330, F8 — АВТОКЕЙС ВКЛ/ВЫКЛ

; =========================================================
; АВТОКЕЙС
; =========================================================

Gui, Tab, 2

Gui, Add, Text, x25 y45 w360 Center, Настройка автокейс
Gui, Add, Text, x25 y72 w360 Center, F8 запускает повторение 1 → 2 → 3 → 4 → 5 → 6

; ---------------------------------------------------------
; ТОЧКА 1
; ---------------------------------------------------------

Gui, Add, GroupBox, x20 y100 w370 h85, Точка 1

Gui, Add, Text, x35 y125, X:
Gui, Add, Edit, x55 y122 w55 vPoint1XInput, %Point1X%

Gui, Add, Text, x120 y125, Y:
Gui, Add, Edit, x140 y122 w55 vPoint1YInput, %Point1Y%

Gui, Add, Text, x205 y125, Задержка:
Gui, Add, Edit, x270 y122 w55 vPoint1DelayInput, %Point1Delay%

Gui, Add, Button, x330 y120 w50 h25 gRecordPoint1, Записать

; ---------------------------------------------------------
; ТОЧКА 2
; ---------------------------------------------------------

Gui, Add, GroupBox, x20 y190 w370 h85, Точка 2

Gui, Add, Text, x35 y215, X:
Gui, Add, Edit, x55 y212 w55 vPoint2XInput, %Point2X%

Gui, Add, Text, x120 y215, Y:
Gui, Add, Edit, x140 y212 w55 vPoint2YInput, %Point2Y%

Gui, Add, Text, x205 y215, Задержка:
Gui, Add, Edit, x270 y212 w55 vPoint2DelayInput, %Point2Delay%

Gui, Add, Button, x330 y210 w50 h25 gRecordPoint2, Записать

; ---------------------------------------------------------
; ТОЧКА 3
; ---------------------------------------------------------

Gui, Add, GroupBox, x20 y280 w370 h85, Точка 3

Gui, Add, Text, x35 y305, X:
Gui, Add, Edit, x55 y302 w55 vPoint3XInput, %Point3X%

Gui, Add, Text, x120 y305, Y:
Gui, Add, Edit, x140 y302 w55 vPoint3YInput, %Point3Y%

Gui, Add, Text, x205 y305, Задержка:
Gui, Add, Edit, x270 y302 w55 vPoint3DelayInput, %Point3Delay%

Gui, Add, Button, x330 y300 w50 h25 gRecordPoint3, Записать

; ---------------------------------------------------------
; ТОЧКА 4
; ---------------------------------------------------------

Gui, Add, GroupBox, x20 y370 w370 h85, Точка 4

Gui, Add, Text, x35 y395, X:
Gui, Add, Edit, x55 y392 w55 vPoint4XInput, %Point4X%

Gui, Add, Text, x120 y395, Y:
Gui, Add, Edit, x140 y392 w55 vPoint4YInput, %Point4Y%

Gui, Add, Text, x205 y395, Задержка:
Gui, Add, Edit, x270 y392 w55 vPoint4DelayInput, %Point4Delay%

Gui, Add, Button, x330 y390 w50 h25 gRecordPoint4, Записать

; ---------------------------------------------------------
; ТОЧКА 5
; ---------------------------------------------------------

Gui, Add, GroupBox, x20 y460 w370 h85, Точка 5

Gui, Add, Text, x35 y485, X:
Gui, Add, Edit, x55 y482 w55 vPoint5XInput, %Point5X%

Gui, Add, Text, x120 y485, Y:
Gui, Add, Edit, x140 y482 w55 vPoint5YInput, %Point5Y%

Gui, Add, Text, x205 y485, Задержка:
Gui, Add, Edit, x270 y482 w55 vPoint5DelayInput, %Point5Delay%

Gui, Add, Button, x330 y480 w50 h25 gRecordPoint5, Записать

; ---------------------------------------------------------
; ТОЧКА 6
; ---------------------------------------------------------

Gui, Add, GroupBox, x20 y550 w370 h85, Точка 6

Gui, Add, Text, x35 y575, X:
Gui, Add, Edit, x55 y572 w55 vPoint6XInput, %Point6X%

Gui, Add, Text, x120 y575, Y:
Gui, Add, Edit, x140 y572 w55 vPoint6YInput, %Point6Y%

Gui, Add, Text, x205 y575, Задержка:
Gui, Add, Edit, x270 y572 w55 vPoint6DelayInput, %Point6Delay%

Gui, Add, Button, x330 y570 w50 h25 gRecordPoint6, Записать

; ---------------------------------------------------------
; ЗАДЕРЖКА ПЕРЕД НОВЫМ ЦИКЛОМ
; ---------------------------------------------------------

Gui, Add, GroupBox, x20 y645 w370 h75, Новый цикл

Gui, Add, Text, x35 y675 w190, После точки 6 (мс):
Gui, Add, Edit, x240 y672 w110 vFiveCycleDelayInput, %FiveCycleDelay%

Gui, Add, Button, x100 y735 w220 h35 gSaveSettings, Сохранить настройки

Gui, Tab

Gui, Show, w420 h860, Настройки скрипта
return

; =========================================================
; ЗАПИСЬ КООРДИНАТ
; =========================================================

RecordPoint1:
ToolTip, Наведи мышь на точку 1 и нажми ЛКМ
KeyWait, LButton
KeyWait, LButton, D
MouseGetPos, Point1XInput, Point1YInput
GuiControl,, Point1XInput, %Point1XInput%
GuiControl,, Point1YInput, %Point1YInput%
ToolTip
return

RecordPoint2:
ToolTip, Наведи мышь на точку 2 и нажми ЛКМ
KeyWait, LButton
KeyWait, LButton, D
MouseGetPos, Point2XInput, Point2YInput
GuiControl,, Point2XInput, %Point2XInput%
GuiControl,, Point2YInput, %Point2YInput%
ToolTip
return

RecordPoint3:
ToolTip, Наведи мышь на точку 3 и нажми ЛКМ
KeyWait, LButton
KeyWait, LButton, D
MouseGetPos, Point3XInput, Point3YInput
GuiControl,, Point3XInput, %Point3XInput%
GuiControl,, Point3YInput, %Point3YInput%
ToolTip
return

RecordPoint4:
ToolTip, Наведи мышь на точку 4 и нажми ЛКМ
KeyWait, LButton
KeyWait, LButton, D
MouseGetPos, Point4XInput, Point4YInput
GuiControl,, Point4XInput, %Point4XInput%
GuiControl,, Point4YInput, %Point4YInput%
ToolTip
return

RecordPoint5:
ToolTip, Наведи мышь на точку 5 и нажми ЛКМ
KeyWait, LButton
KeyWait, LButton, D
MouseGetPos, Point5XInput, Point5YInput
GuiControl,, Point5XInput, %Point5XInput%
GuiControl,, Point5YInput, %Point5YInput%
ToolTip
return

RecordPoint6:
ToolTip, Наведи мышь на точку 6 и нажми ЛКМ
KeyWait, LButton
KeyWait, LButton, D
MouseGetPos, Point6XInput, Point6YInput
GuiControl,, Point6XInput, %Point6XInput%
GuiControl,, Point6YInput, %Point6YInput%
ToolTip
return

; =========================================================
; СОХРАНЕНИЕ
; =========================================================

SaveSettings:
Gui, Submit, NoHide

if (WDelayInput < 1 || WaitDelayInput < 1 || ClickDelayInput < 1) {
MsgBox, 48, Ошибка, Проверьте основные настройки.
return
}

if (MouseDownInput < 0) {
MsgBox, 48, Ошибка, Смещение мыши не может быть отрицательным.
return
}

if (Point1DelayInput < 0
|| Point2DelayInput < 0
|| Point3DelayInput < 0
|| Point4DelayInput < 0
|| Point5DelayInput < 0
|| Point6DelayInput < 0
|| FiveCycleDelayInput < 0) {


MsgBox, 48, Ошибка, Задержки не могут быть отрицательными.
return


}

; =========================================================
; ОСНОВНЫЕ
; =========================================================

WDelay := WDelayInput
WaitDelay := WaitDelayInput
ClickDelay := ClickDelayInput
MouseDown := MouseDownInput

; =========================================================
; КООРДИНАТЫ
; =========================================================

Point1X := Point1XInput
Point1Y := Point1YInput

Point2X := Point2XInput
Point2Y := Point2YInput

Point3X := Point3XInput
Point3Y := Point3YInput

Point4X := Point4XInput
Point4Y := Point4YInput

Point5X := Point5XInput
Point5Y := Point5YInput

Point6X := Point6XInput
Point6Y := Point6YInput

; =========================================================
; ОТДЕЛЬНЫЕ ЗАДЕРЖКИ
; =========================================================

Point1Delay := Point1DelayInput
Point2Delay := Point2DelayInput
Point3Delay := Point3DelayInput
Point4Delay := Point4DelayInput
Point5Delay := Point5DelayInput
Point6Delay := Point6DelayInput

FiveCycleDelay := FiveCycleDelayInput

; =========================================================
; INI
; =========================================================

IniWrite, %WDelay%, %IniFile%, Settings, WDelay
IniWrite, %WaitDelay%, %IniFile%, Settings, WaitDelay
IniWrite, %ClickDelay%, %IniFile%, Settings, ClickDelay
IniWrite, %MouseDown%, %IniFile%, Settings, MouseDown

IniWrite, %Point1X%, %IniFile%, Points, Point1X
IniWrite, %Point1Y%, %IniFile%, Points, Point1Y

IniWrite, %Point2X%, %IniFile%, Points, Point2X
IniWrite, %Point2Y%, %IniFile%, Points, Point2Y

IniWrite, %Point3X%, %IniFile%, Points, Point3X
IniWrite, %Point3Y%, %IniFile%, Points, Point3Y

IniWrite, %Point4X%, %IniFile%, Points, Point4X
IniWrite, %Point4Y%, %IniFile%, Points, Point4Y

IniWrite, %Point5X%, %IniFile%, Points, Point5X
IniWrite, %Point5Y%, %IniFile%, Points, Point5Y

IniWrite, %Point6X%, %IniFile%, Points, Point6X
IniWrite, %Point6Y%, %IniFile%, Points, Point6Y

IniWrite, %Point1Delay%, %IniFile%, Points, Point1Delay
IniWrite, %Point2Delay%, %IniFile%, Points, Point2Delay
IniWrite, %Point3Delay%, %IniFile%, Points, Point3Delay
IniWrite, %Point4Delay%, %IniFile%, Points, Point4Delay
IniWrite, %Point5Delay%, %IniFile%, Points, Point5Delay
IniWrite, %Point6Delay%, %IniFile%, Points, Point6Delay

IniWrite, %FiveCycleDelay%, %IniFile%, Points, FiveCycleDelay

; =========================================================
; ОБНОВЛЯЕМ АВТОКЛИКЕРЫ
; =========================================================

if (toggle) {
SetTimer, AutoClick, Off
SetTimer, AutoClick, %ClickDelay%
}

if (insertToggle) {
SetTimer, InsertAutoClick, Off
SetTimer, InsertAutoClick, %ClickDelay%
}

MsgBox, 64, Готово, Настройки сохранены.
return

; =========================================================
; F6 — ОСНОВНОЙ СКРИПТ
; =========================================================

F6::
toggle := !toggle

if (toggle) {
SetTimer, MainLoop, -10
SetTimer, AutoClick, %ClickDelay%
ToolTip, Основной скрипт: ВКЛ
}
else {
SetTimer, MainLoop, Off
SetTimer, AutoClick, Off
ToolTip, Основной скрипт: ВЫКЛ
}

SetTimer, RemoveToolTip, -1000
return

; =========================================================
; INSERT — АВТОКЛИКЕР
; =========================================================

Insert::
insertToggle := !insertToggle

if (insertToggle) {
SetTimer, InsertAutoClick, %ClickDelay%
ToolTip, Автокликер Insert: ВКЛ
}
else {
SetTimer, InsertAutoClick, Off
ToolTip, Автокликер Insert: ВЫКЛ
}

SetTimer, RemoveToolTip, -1000
return

; =========================================================
; F8 — 6 ТОЧЕК ВКЛ/ВЫКЛ
; =========================================================

F8::
fiveClickToggle := !fiveClickToggle

if (fiveClickToggle) {
SetTimer, FivePointClick, -10
ToolTip, 6 точек: ВКЛ
}
else {
SetTimer, FivePointClick, Off
ToolTip, 6 точек: ВЫКЛ
}

SetTimer, RemoveToolTip, -1000
return

; =========================================================
; ЦИКЛ 6 ТОЧЕК
; =========================================================

FivePointClick:

if (!fiveClickToggle)
return

; =========================================================
; ПЕРЕД ТОЧКОЙ 1
; =========================================================

Sleep, %Point1Delay%

if (!fiveClickToggle)
return

Click, %Point1X%, %Point1Y%

; =========================================================
; ПЕРЕД ТОЧКОЙ 2
; =========================================================

Sleep, %Point2Delay%

if (!fiveClickToggle)
return

Click, %Point2X%, %Point2Y%

; =========================================================
; ПЕРЕД ТОЧКОЙ 3
; =========================================================

Sleep, %Point3Delay%

if (!fiveClickToggle)
return

Click, %Point3X%, %Point3Y%

; =========================================================
; ПЕРЕД ТОЧКОЙ 4
; =========================================================

Sleep, %Point4Delay%

if (!fiveClickToggle)
return

Click, %Point4X%, %Point4Y%

; =========================================================
; ПЕРЕД ТОЧКОЙ 5
; =========================================================

Sleep, %Point5Delay%

if (!fiveClickToggle)
return

Click, %Point5X%, %Point5Y%

; =========================================================
; ПЕРЕД ТОЧКОЙ 6
; =========================================================

Sleep, %Point6Delay%

if (!fiveClickToggle)
return

Click, %Point6X%, %Point6Y%

; =========================================================
; ПЕРЕД НОВЫМ ЦИКЛОМ
; =========================================================

Sleep, %FiveCycleDelay%

if (!fiveClickToggle)
return

SetTimer, FivePointClick, -10

return

; =========================================================
; ОСНОВНОЙ ЦИКЛ
; =========================================================

MainLoop:

if (!toggle)
return

WinGet, javaID, ID, ahk_exe javaw.exe

if (!javaID) {
SetTimer, MainLoop, -1000
return
}

; J два раза
ControlSend,, {j}, ahk_id %javaID%

Sleep, 150

ControlSend,, {j}, ahk_id %javaID%

; Задержка перед движением мыши — 100 мс
Sleep, 200

; Мышь вниз
MouseMove, 0, %MouseDown%, 0, R

; W
ControlSend,, {w down}, ahk_id %javaID%

Sleep, %WDelay%

ControlSend,, {w up}, ahk_id %javaID%

; Ожидание перед O
Sleep, %WaitDelay%

if (!toggle)
return

; O
ControlSend,, {o}, ahk_id %javaID%

Sleep, 100

; Следующий цикл
SetTimer, MainLoop, -10

return

; =========================================================
; АВТОКЛИКЕР F6
; =========================================================

AutoClick:

if (!toggle)
return

WinGet, javaID, ID, ahk_exe javaw.exe

if (!javaID)
return

PostMessage, 0x201, 0x0001, 0,, ahk_id %javaID%
PostMessage, 0x202, 0x0000, 0,, ahk_id %javaID%

return

; =========================================================
; АВТОКЛИКЕР INSERT
; =========================================================

InsertAutoClick:

if (!insertToggle)
return

WinGet, javaID, ID, ahk_exe javaw.exe

if (!javaID)
return

PostMessage, 0x201, 0x0001, 0,, ahk_id %javaID%
PostMessage, 0x202, 0x0000, 0,, ahk_id %javaID%

return

; =========================================================
; TOOLTIP
; =========================================================

RemoveToolTip:
ToolTip
return

; =========================================================
; ЗАКРЫТИЕ ОКНА
; =========================================================

GuiClose:
GuiEscape:
Gui, Hide
return


