import com.shumai.taczpip.client.HudOpticRules;
import java.util.List;
public class HudOpticRulesTest {
    record Node(boolean geometry,boolean lit,List<Node> children) {}
    static Node n(boolean geometry,boolean lit,Node... children){return new Node(geometry,lit,List.of(children));}
    static boolean hud(Node root){return hud(root,null);}
    static boolean hud(Node root,Node ring){return HudOpticRules.useNativeHud(root,ring,Node::children,Node::geometry,Node::lit);}
    public static void main(String[] args){
        if(!hud(n(false,false,n(true,true)))) throw new AssertionError("HUD child");
        if(!hud(n(false,false,n(false,true,n(true,false))))) throw new AssertionError("inherited emission");
        if(hud(n(false,false,n(true,false)))) throw new AssertionError("physical child aperture");
        if(hud(n(false,false,n(true,true),n(true,false)))) throw new AssertionError("mixed aperture");
        if(hud(n(false,false))) throw new AssertionError("empty geometry");
        if(hud(n(true,false))) throw new AssertionError("ordinary aperture");
        var emissiveLens=n(false,false,n(true,true));
        if(hud(emissiveLens,n(true,false))) throw new AssertionError("S7 / Z750 physical ring");
        if(!hud(emissiveLens,n(false,false,n(true,false),n(true,false)))) throw new AssertionError("Helena HUD");
        System.out.println("HUD structural classification: all eight cases passed");
    }
}
