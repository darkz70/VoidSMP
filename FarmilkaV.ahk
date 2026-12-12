#Persistent
#SingleInstance Force
SetTitleMatchMode, 2
SetBatchLines, -1
#InstallKeybdHook
#InstallMouseHook

IniFile := A_ScriptDir "\settings.ini"

; =========================================================
; ОСНОВНЫЕ НАСТРОЙКИ
; =========================================================

IniRead, ClickDelay, %IniFile%, Settings, ClickDelay, 50

; =========================================================
; АВТОКЕЙС (F8) - одна точка
; =========================================================

IniRead, CaseX, %IniFile%, AutoCase, CaseX, 0
IniRead, CaseY, %IniFile%, AutoCase, CaseY, 0
IniRead, CaseDelay, %IniFile%, AutoCase, CaseDelay, 1000

; =========================================================
; СОСТОЯНИЯ
; =========================================================

toggle := false       ; F6 - Раш/Фарм (W + клик)
insertToggle := false ; Insert - Автокликер (клик в центр)
caseToggle := false   ; F8 - Автокейс (одна точка)

; =========================================================
; КОНСТАНТЫ ДЛЯ РЕСАЙЗА (определяем ДО GUI)
; =========================================================

global OrigW := 420
global OrigH := 605
global OrigTabW := 400
global OrigTabH := 565

; Массив для хранения оригинальных позиций контролов
global CtrlCount := 0

; Функция добавления контрола (ДОЛЖНА БЫТЬ ОПРЕДЕЛЕНА ДО ВЫЗОВА)
AddCtrl(Name, X, Y, W, H) {
    global CtrlCount
    CtrlCount++
    CtrlName%CtrlCount% := Name
    CtrlX%CtrlCount% := X
    CtrlY%CtrlCount% := Y
    CtrlW%CtrlCount% := W
    CtrlH%CtrlCount% := H
}

; =========================================================
; ПРОВЕРКА ПРАВ АДМИНИСТРАТОРА
; =========================================================

CheckAdmin() {
    try {
        if !A_IsAdmin {
            MsgBox, 48, Важно!, Скрипт НЕ запущен от имени администратора.`n`nПКМ по файлу .ahk -> "Run as Administrator"`nИначе ввод в игру не будет работать.
        }
    }
}

; =========================================================
; ПОИСК ОКНА MINECRAFT / VIMEWORLD
; =========================================================

GetMCWindow() {
    ; Пробуем по заголовку (самое надежное для Send/Click)
    WinGet, id, ID, Minecraft
    if (id)
        return id
    WinGet, id, ID, Vimeworld
    if (id)
        return id
    WinGet, id, ID, VimeWorld
    if (id)
        return id
    ; Фоллбек: по процессу
    WinGet, id, ID, ahk_exe javaw.exe
    if (id)
        return id
    WinGet, id, ID, ahk_exe java.exe
    return id
}

; =========================================================
; ОКНО НАСТРОЕК (две вкладки)
; =========================================================

CheckAdmin()

Gui, Font, s10, Segoe UI
Gui, +Resize

; Таб с двумя вкладками
Gui, Add, Tab2, x10 y10 w400 h565 vMainTab, Основные настройки|АВТОКЕЙС

; =========================================================
; ВКЛАДКА 1: ОСНОВНЫЕ НАСТРОЙКИ - Vimeworld Solo Leveling
; =========================================================

Gui, Tab, 1

AddCtrl("TxtTitle1", 30, 30, 350, 20)
Gui, Add, Text, x30 y30 w350 Center, FARMILKA

AddCtrl("TxtTitle2", 30, 55, 350, 20)
Gui, Add, Text, x30 y55 w350 Center, Vimeworld Solo Leveling

AddCtrl("GrpFarm", 20, 80, 370, 100)
Gui, Add, GroupBox, x20 y80 w370 h100, Фарм / Раш (F6)

AddCtrl("TxtClickDelay", 35, 105, 190, 20)
Gui, Add, Text, x35 y105 w190, Интервал клика (мс):
AddCtrl("EdtClickDelay", 240, 102, 110, 25)
Gui, Add, Edit, x240 y102 w110 vClickDelayInput, %ClickDelay%

AddCtrl("TxtClickInfo", 35, 135, 320, 20)
Gui, Add, Text, x35 y135 w320, 50 мс = ~20 кликов/сек (атака по крестику)

AddCtrl("TxtF6Info", 35, 160, 320, 20)
Gui, Add, Text, x35 y160 w320, F6: зажимает W + автоклик в центр экрана

AddCtrl("GrpAutoClick", 20, 190, 370, 85)
Gui, Add, GroupBox, x20 y190 w370 h85, Автокликер (Insert)

AddCtrl("TxtInsInfo", 35, 215, 320, 20)
Gui, Add, Text, x35 y215 w320, Клик в центр экрана (атака по крестику)

AddCtrl("TxtInsDelay", 35, 240, 190, 20)
Gui, Add, Text, x35 y240 w190, Интервал клика (мс):
AddCtrl("EdtInsClickDelay", 240, 237, 110, 25)
Gui, Add, Edit, x240 y237 w110 vInsClickDelayInput, %ClickDelay%

AddCtrl("GrpControl", 20, 285, 370, 100)
Gui, Add, GroupBox, x20 y285 w370 h100, Управление

AddCtrl("TxtF6", 35, 310, 220, 20)
Gui, Add, Text, x35 y310 w220, F6 — Фарм/Раш (W + клик) ВКЛ/ВЫКЛ
AddCtrl("LblF6Status", 260, 310, 120, 20)
Gui, Add, Text, x260 y310 w120 Center vLblF6Status cRed, СТОП

AddCtrl("TxtIns", 35, 335, 220, 20)
Gui, Add, Text, x35 y335 w220, Insert — Автокликер (центр) ВКЛ/ВЫКЛ
AddCtrl("LblInsStatus", 260, 335, 120, 20)
Gui, Add, Text, x260 y335 w120 Center vLblInsStatus cRed, СТОП

AddCtrl("BtnSave", 100, 370, 220, 30)
Gui, Add, Button, x100 y370 w220 h30 gSaveSettings, Сохранить настройки

; =========================================================
; ВКЛАДКА 2: АВТОКЕЙС (F8) - минимально: одна точка + задержка
; =========================================================

Gui, Tab, 2

AddCtrl("TxtCaseTitle", 25, 30, 360, 20)
Gui, Add, Text, x25 y30 w360 Center, Автокейс (F8)

AddCtrl("TxtCaseInfo", 25, 55, 360, 20)
Gui, Add, Text, x25 y55 w360 Center, Клик по кнопке "Открыть за любую сумму монет"

; ----------------------------------------------------------
; ТОЧКА КЕЙСА
; ----------------------------------------------------------
AddCtrl("GrpCasePoint", 20, 85, 370, 80)
Gui, Add, GroupBox, x20 y85 w370 h80, Кнопка кейса

AddCtrl("TxtCaseX", 35, 110, 20, 20)
Gui, Add, Text, x35 y110, X:
AddCtrl("EdtCaseX", 55, 107, 80, 25)
Gui, Add, Edit, x55 y107 w80 vCaseXInput, %CaseX%

AddCtrl("TxtCaseY", 150, 110, 20, 20)
Gui, Add, Text, x150 y110, Y:
AddCtrl("EdtCaseY", 170, 107, 80, 25)
Gui, Add, Edit, x170 y107 w80 vCaseYInput, %CaseY%

AddCtrl("BtnRecCase", 270, 105, 100, 25)
Gui, Add, Button, x270 y105 w100 h25 gRecordCasePoint, Записать точку

AddCtrl("TxtCaseDelay", 35, 140, 190, 20)
Gui, Add, Text, x35 y140 w190, Задержка между кликами (мс):
AddCtrl("EdtCaseDelay", 240, 137, 110, 25)
Gui, Add, Edit, x240 y137 w110 vCaseDelayInput, %CaseDelay%

AddCtrl("TxtCaseDelayInfo", 35, 165, 320, 20)
Gui, Add, Text, x35 y165 w320, 1000 мс = 1 клик в сек

; Статус F8
AddCtrl("GrpCaseControl", 20, 185, 370, 70)
Gui, Add, GroupBox, x20 y185 w370 h70, Управление

AddCtrl("TxtF8", 35, 210, 220, 20)
Gui, Add, Text, x35 y210 w220, F8 — Автокейс ВКЛ/ВЫКЛ
AddCtrl("LblF8Status", 260, 210, 120, 20)
Gui, Add, Text, x260 y210 w120 Center vLblF8Status cRed, СТОП

AddCtrl("BtnSave2", 100, 270, 220, 30)
Gui, Add, Button, x100 y270 w220 h30 gSaveSettings, Сохранить настройки

Gui, Tab

Gui, Show, w420 h480 xCenter yCenter, Настройки скрипта
return

; =========================================================
; ОБРАБОТЧИК ИЗМЕНЕНИЯ РАЗМЕРА ОКНА
; =========================================================

GuiSize:
    if (A_GuiWidth < 350) {
        Gui, Show, w350
        return
    }
    if (A_GuiHeight < 350) {
        Gui, Show, h350
        return
    }

    NewTabW := A_GuiWidth - 20
    NewTabH := A_GuiHeight - 20
    GuiControl, Move, MainTab, x10 y10 w%NewTabW% h%NewTabH%

    TabScaleX := NewTabW / OrigTabW
    TabScaleY := NewTabH / OrigTabH

    Loop, %CtrlCount% {
        CtrlName := CtrlName%A_Index%
        OrigX := CtrlX%A_Index%
        OrigY := CtrlY%A_Index%
        OrigW := CtrlW%A_Index%
        OrigH := CtrlH%A_Index%

        NewX := Round(OrigX * TabScaleX)
        NewY := Round(OrigY * TabScaleY)
        NewW := Round(OrigW * TabScaleX)
        NewH := Round(OrigH * TabScaleY)

        if (NewW < 20) NewW := 20
        if (NewH < 15) NewH := 15

        GuiControl, Move, %CtrlName%, x%NewX% y%NewY% w%NewW% h%NewH%
    }
return

; =========================================================
; ЗАПИСЬ ТОЧКИ КЕЙСА
; =========================================================

RecordCasePoint:
ToolTip, Наведи на кнопку "Открыть за любую сумму" и нажми ЛКМ
KeyWait, LButton
KeyWait, LButton, D
MouseGetPos, x, y
GuiControl,, CaseXInput, %x%
GuiControl,, CaseYInput, %y%
ToolTip
return

; =========================================================
; СОХРАНЕНИЕ
; =========================================================

SaveSettings:
Gui, Submit, NoHide

if (ClickDelayInput < 1 || InsClickDelayInput < 1 || CaseDelayInput < 1) {
    MsgBox, 48, Ошибка, Проверьте интервалы клика.
    return
}

ClickDelay := ClickDelayInput
CaseX := CaseXInput
CaseY := CaseYInput
CaseDelay := CaseDelayInput

IniWrite, %ClickDelay%, %IniFile%, Settings, ClickDelay

IniWrite, %CaseX%, %IniFile%, AutoCase, CaseX
IniWrite, %CaseY%, %IniFile%, AutoCase, CaseY
IniWrite, %CaseDelay%, %IniFile%, AutoCase, CaseDelay

if (toggle) {
    SetTimer, FarmLoop, Off
    SetTimer, FarmLoop, -10
    SetTimer, FarmClick, Off
    SetTimer, FarmClick, %ClickDelay%
}

if (insertToggle) {
    SetTimer, InsertClick, Off
    SetTimer, InsertClick, %ClickDelay%
}

if (caseToggle) {
    SetTimer, CaseClick, Off
    SetTimer, CaseClick, %CaseDelay%
}

MsgBox, 64, Готово, Настройки сохранены.
return

; =========================================================
; F6 — ФАРМ/РАШ: зажимает W + автоклик в центр экрана
; =========================================================

F6::
toggle := !toggle

if (toggle) {
    SetTimer, FarmLoop, -10
    SetTimer, FarmClick, %ClickDelay%
    ToolTip, Фарм/Раш: ВКЛ (W + клик)
    GuiControl, +cGreen, LblF6Status
    GuiControl,, LblF6Status, АКТИВНО
}
else {
    SetTimer, FarmLoop, Off
    SetTimer, FarmClick, Off
    ; Отпускаем W при выключении
    mcID := GetMCWindow()
    if (mcID) {
        WinActivate, ahk_id %mcID%
        Send, {w up}
    }
    ToolTip, Фарм/Раш: ВЫКЛ
    GuiControl, +cRed, LblF6Status
    GuiControl,, LblF6Status, СТОП
}

SetTimer, RemoveToolTip, -1000
return

; Цикл удержания W через Send в активное окно
FarmLoop:
if (!toggle)
    return

mcID := GetMCWindow()
if (!mcID) {
    SetTimer, FarmLoop, -1000
    return
}

; Активируем окно и зажимаем W
WinActivate, ahk_id %mcID%
Send, {w down}

SetTimer, FarmLoop, -10
return

; Автоклик в центр экрана (крестик)
FarmClick:
if (!toggle)
    return

mcID := GetMCWindow()
if (!mcID) {
    SetTimer, FarmClick, %ClickDelay%
    return
}

WinActivate, ahk_id %mcID%
Click
return

; =========================================================
; INSERT — АВТОКЛИКЕР: клик в центр экрана
; =========================================================

Insert::
insertToggle := !insertToggle

if (insertToggle) {
    SetTimer, InsertClick, %ClickDelay%
    ToolTip, Автокликер: ВКЛ (центр экрана)
    GuiControl, +cGreen, LblInsStatus
    GuiControl,, LblInsStatus, АКТИВНО
}
else {
    SetTimer, InsertClick, Off
    ToolTip, Автокликер: ВЫКЛ
    GuiControl, +cRed, LblInsStatus
    GuiControl,, LblInsStatus, СТОП
}

SetTimer, RemoveToolTip, -1000
return

InsertClick:
if (!insertToggle)
    return

mcID := GetMCWindow()
if (!mcID)
    return

WinActivate, ahk_id %mcID%
Click
return

; =========================================================
; F8 — АВТОКЕЙС: клик по одной точке с задержкой
; =========================================================

F8::
caseToggle := !caseToggle

if (caseToggle) {
    if (CaseX = 0 && CaseY = 0) {
        MsgBox, 48, Ошибка, Сначала запиши точку кнопки кейса во вкладке АВТОКЕЙС!
        caseToggle := false
        return
    }
    SetTimer, CaseClick, %CaseDelay%
    ToolTip, Автокейс: ВКЛ
    GuiControl, +cGreen, LblF8Status
    GuiControl,, LblF8Status, АКТИВНО
}
else {
    SetTimer, CaseClick, Off
    ToolTip, Автокейс: ВЫКЛ
    GuiControl, +cRed, LblF8Status
    GuiControl,, LblF8Status, СТОП
}

SetTimer, RemoveToolTip, -1000
return

CaseClick:
if (!caseToggle)
    return

mcID := GetMCWindow()
if (!mcID)
    return

WinActivate, ahk_id %mcID%
Click, %CaseX%, %CaseY%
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