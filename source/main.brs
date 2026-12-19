sub Main(args = invalid as Object)
    screen = CreateObject("roSGScreen")
    port = CreateObject("roMessagePort")
    screen.SetMessagePort(port)
    input = CreateObject("roInput")
    input.SetMessagePort(port)
    deviceInfo = CreateObject("roDeviceInfo")
    memoryMonitor = CreateObject("roAppMemoryMonitor")
    subscribed = false
    if memoryMonitor <> invalid
        memoryMonitor.SetMessagePort(port)
        limits = memoryMonitor.GetChannelMemoryLimit()
        print "Free Videowall: foreground memory limit "; limits.maxForegroundMemory
        os = deviceInfo.GetOSVersion()
        if Val(os.major) > 15 or (Val(os.major) = 15 and Val(os.minor) >= 2)
            subscribed = memoryMonitor.EnableMemoryWarningEvent(true)
        end if
    end if
    if not subscribed
        deviceInfo.SetMessagePort(port)
        deviceInfo.EnableLowGeneralMemoryEvent(true)
    end if
    scene = screen.CreateScene("PlayerScene")
    scene.observeField("exitRequested", port)
    screen.Show()
    handleLaunch(scene, args)
    scene.signalBeacon("AppLaunchComplete")
    while true
        event = wait(0, port)
        if type(event) = "roSGNodeEvent"
            if event.getField() = "exitRequested" and event.getData() = true
                screen.Close()
                return
            end if
        else if type(event) = "roSGScreenEvent"
            if event.IsScreenClosed() then return
        else if type(event) = "roInputEvent"
            if event.IsInput() then handleLaunch(scene, event.GetInfo())
        else if type(event) = "roAppMemoryNotificationEvent"
            logMemory(memoryMonitor)
        else if type(event) = "roDeviceInfoEvent"
            if event.GetInfo().generalMemoryLevel <> invalid then logMemory(memoryMonitor)
        end if
    end while
end sub

sub logMemory(monitor as Object)
    if monitor = invalid then return
    print "Free Videowall: memory use "; monitor.GetMemoryLimitPercent(); "%, available "; monitor.GetChannelAvailableMemory(); " KB"
end sub

sub handleLaunch(scene as Object, args as Object)
    ' The player is the only destination. Never interpret IDs as paths or URLs.
    if args = invalid then return
    if args.contentId = "usb-playlist" then scene.openPlaylist = true
end sub
