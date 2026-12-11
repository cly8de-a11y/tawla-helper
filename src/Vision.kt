package com.tawla.helper

// Reads the board and the dice from screen pixels (ARGB ints, row stride st).
// Every position is relative to the board box, so it works on any phone size.

class Box(val x0: Int, val y0: Int, val bw: Int, val bh: Int)

// col: 0 = empty, 1 = white checkers, 2 = black checkers. cnt: number of checkers.
// Index 0..11 = top row left->right, 12..23 = bottom row left->right.
class Reading(val box: Box, val col: IntArray, val cnt: IntArray, val dice: IntArray?) {
    fun signature(): String {
        val sb = StringBuilder()
        for (k in 0 until 24) {
            sb.append(col[k]).append(':').append(cnt[k]).append(',')
        }
        sb.append('|')
        val d = dice
        if (d != null) sb.append(d[0]).append(',').append(d[1])
        return sb.toString()
    }
}

object Vision {
    // Layout measured on a 1920x872 recording of the game (board box x 412..1507, y 10..853).
    private val REF_X0 = 412.0
    private val REF_W = 1095.0
    private val REF_Y0 = 10.0
    private val REF_H = 843.0
    private val TOP_V0 = (70.0 - REF_Y0) / REF_H
    private val TOP_DV = 64.0 / REF_H
    private val BOT_V0 = (797.0 - REF_Y0) / REF_H
    private val BOT_DV = -70.0 / REF_H

    // digit templates for the dice faces (14x18, zero mean, unit norm), digits 1..6
    private val TPL: Array<FloatArray> = arrayOf(
        floatArrayOf(
            -0.0899f, -0.0775f, -0.0612f, -0.0426f, -0.0389f, -0.0475f, -0.0602f, -0.0655f, -0.0611f, -0.0554f, -0.0524f, -0.0604f, -0.0660f, -0.0665f,
            -0.0772f, -0.0663f, -0.0485f, -0.0247f, -0.0072f, -0.0057f, -0.0189f, -0.0273f, -0.0274f, -0.0238f, -0.0209f, -0.0351f, -0.0514f, -0.0589f,
            -0.0642f, -0.0481f, -0.0244f, -0.0051f, 0.0173f, 0.0335f, 0.0284f, 0.0056f, 0.0036f, 0.0148f, 0.0106f, -0.0124f, -0.0426f, -0.0641f,
            -0.0611f, -0.0359f, -0.0099f, 0.0046f, 0.0173f, 0.0321f, 0.0351f, 0.0206f, 0.0219f, 0.0309f, 0.0231f, -0.0037f, -0.0426f, -0.0713f,
            -0.0656f, -0.0275f, -0.0031f, 0.0136f, 0.0228f, 0.0265f, 0.0312f, 0.0340f, 0.0335f, 0.0239f, 0.0106f, -0.0114f, -0.0467f, -0.0760f,
            -0.0665f, -0.0427f, -0.0193f, 0.0033f, 0.0302f, 0.0478f, 0.0617f, 0.0589f, 0.0553f, 0.0423f, 0.0061f, -0.0237f, -0.0554f, -0.0767f,
            -0.0684f, -0.0598f, -0.0407f, -0.0162f, 0.0243f, 0.0680f, 0.1018f, 0.0874f, 0.0698f, 0.0479f, -0.0093f, -0.0433f, -0.0650f, -0.0782f,
            -0.0687f, -0.0691f, -0.0610f, -0.0355f, 0.0147f, 0.0765f, 0.1244f, 0.1173f, 0.0912f, 0.0506f, -0.0221f, -0.0566f, -0.0726f, -0.0810f,
            -0.0684f, -0.0707f, -0.0707f, -0.0497f, 0.0061f, 0.0826f, 0.1277f, 0.1302f, 0.1026f, 0.0501f, -0.0244f, -0.0595f, -0.0753f, -0.0844f,
            -0.0737f, -0.0688f, -0.0706f, -0.0522f, 0.0040f, 0.0893f, 0.1317f, 0.1413f, 0.1117f, 0.0511f, -0.0167f, -0.0569f, -0.0762f, -0.0839f,
            -0.0858f, -0.0689f, -0.0612f, -0.0434f, 0.0145f, 0.0991f, 0.1473f, 0.1589f, 0.1280f, 0.0667f, -0.0100f, -0.0570f, -0.0777f, -0.0819f,
            -0.0904f, -0.0715f, -0.0547f, -0.0260f, 0.0263f, 0.0947f, 0.1447f, 0.1527f, 0.1237f, 0.0744f, -0.0049f, -0.0536f, -0.0688f, -0.0747f,
            -0.0808f, -0.0699f, -0.0484f, -0.0080f, 0.0337f, 0.0663f, 0.1268f, 0.1299f, 0.0926f, 0.0570f, 0.0033f, -0.0349f, -0.0484f, -0.0655f,
            -0.0721f, -0.0586f, -0.0339f, 0.0127f, 0.0398f, 0.0501f, 0.1107f, 0.1255f, 0.0848f, 0.0441f, 0.0267f, 0.0005f, -0.0261f, -0.0551f,
            -0.0573f, -0.0389f, -0.0111f, 0.0242f, 0.0451f, 0.0579f, 0.0924f, 0.1254f, 0.1105f, 0.0771f, 0.0624f, 0.0411f, -0.0010f, -0.0395f,
            -0.0459f, -0.0257f, -0.0012f, 0.0214f, 0.0419f, 0.0609f, 0.0908f, 0.1203f, 0.1150f, 0.0892f, 0.0678f, 0.0450f, 0.0031f, -0.0281f,
            -0.0532f, -0.0392f, -0.0222f, -0.0036f, 0.0177f, 0.0341f, 0.0743f, 0.0936f, 0.0770f, 0.0497f, 0.0291f, 0.0097f, -0.0186f, -0.0367f,
            -0.0773f, -0.0672f, -0.0583f, -0.0464f, -0.0321f, -0.0199f, 0.0139f, 0.0323f, 0.0185f, -0.0100f, -0.0330f, -0.0483f, -0.0681f, -0.0775f
        ),
        floatArrayOf(
            -0.0980f, -0.0995f, -0.0886f, -0.0719f, -0.0584f, -0.0473f, -0.0437f, -0.0374f, -0.0371f, -0.0585f, -0.0746f, -0.0748f, -0.0836f, -0.0947f,
            -0.0925f, -0.0863f, -0.0736f, -0.0489f, -0.0170f, 0.0191f, 0.0424f, 0.0438f, 0.0208f, -0.0140f, -0.0383f, -0.0451f, -0.0603f, -0.0735f,
            -0.0755f, -0.0653f, -0.0513f, -0.0190f, 0.0278f, 0.0756f, 0.1021f, 0.0957f, 0.0647f, 0.0437f, 0.0215f, -0.0019f, -0.0333f, -0.0509f,
            -0.0581f, -0.0422f, -0.0215f, 0.0027f, 0.0410f, 0.0745f, 0.0906f, 0.0912f, 0.0794f, 0.0676f, 0.0423f, 0.0169f, -0.0133f, -0.0309f,
            -0.0487f, -0.0299f, -0.0086f, 0.0030f, 0.0188f, 0.0357f, 0.0296f, 0.0269f, 0.0440f, 0.0528f, 0.0405f, 0.0252f, -0.0019f, -0.0298f,
            -0.0525f, -0.0322f, -0.0144f, -0.0090f, -0.0119f, -0.0179f, -0.0444f, -0.0454f, -0.0026f, 0.0297f, 0.0413f, 0.0387f, 0.0052f, -0.0460f,
            -0.0653f, -0.0393f, -0.0127f, 0.0047f, 0.0017f, -0.0105f, -0.0388f, -0.0456f, -0.0149f, 0.0170f, 0.0454f, 0.0467f, 0.0043f, -0.0605f,
            -0.0799f, -0.0562f, -0.0109f, 0.0430f, 0.0678f, 0.0860f, 0.0873f, 0.0820f, 0.0721f, 0.0700f, 0.0657f, 0.0287f, -0.0276f, -0.0705f,
            -0.0817f, -0.0509f, 0.0088f, 0.0816f, 0.1163f, 0.1372f, 0.1573f, 0.1593f, 0.1409f, 0.1092f, 0.0621f, 0.0024f, -0.0532f, -0.0795f,
            -0.0700f, -0.0176f, 0.0522f, 0.1083f, 0.0905f, 0.0587f, 0.0689f, 0.0822f, 0.0863f, 0.0592f, 0.0111f, -0.0355f, -0.0736f, -0.0816f,
            -0.0603f, -0.0024f, 0.0788f, 0.1139f, 0.0623f, -0.0237f, -0.0601f, -0.0713f, -0.0491f, -0.0332f, -0.0434f, -0.0610f, -0.0820f, -0.0774f,
            -0.0547f, 0.0070f, 0.0791f, 0.0955f, 0.0444f, -0.0380f, -0.0751f, -0.0855f, -0.0894f, -0.0793f, -0.0619f, -0.0500f, -0.0616f, -0.0766f,
            -0.0456f, 0.0379f, 0.0727f, 0.0656f, 0.0351f, -0.0193f, -0.0627f, -0.0795f, -0.0803f, -0.0685f, -0.0478f, -0.0187f, -0.0188f, -0.0675f,
            -0.0452f, 0.0245f, 0.0674f, 0.0682f, 0.0489f, 0.0109f, -0.0396f, -0.0399f, -0.0059f, 0.0078f, 0.0022f, 0.0080f, -0.0006f, -0.0549f,
            -0.0453f, 0.0023f, 0.0601f, 0.0875f, 0.0955f, 0.0899f, 0.0583f, 0.0624f, 0.0984f, 0.0958f, 0.0452f, 0.0131f, -0.0075f, -0.0436f,
            -0.0482f, -0.0118f, 0.0183f, 0.0591f, 0.1018f, 0.1244f, 0.1228f, 0.1245f, 0.1514f, 0.1311f, 0.0452f, -0.0117f, -0.0374f, -0.0543f,
            -0.0768f, -0.0684f, -0.0495f, -0.0127f, 0.0310f, 0.0657f, 0.0819f, 0.0876f, 0.0964f, 0.0699f, 0.0025f, -0.0433f, -0.0665f, -0.0755f,
            -0.0992f, -0.1023f, -0.0913f, -0.0658f, -0.0346f, -0.0074f, 0.0099f, 0.0131f, 0.0088f, -0.0120f, -0.0492f, -0.0741f, -0.0866f, -0.0961f
        ),
        floatArrayOf(
            -0.0675f, -0.0665f, -0.0659f, -0.0633f, -0.0524f, -0.0422f, -0.0371f, -0.0264f, -0.0182f, -0.0278f, -0.0495f, -0.0762f, -0.0813f, -0.0779f,
            -0.0749f, -0.0641f, -0.0519f, -0.0420f, -0.0215f, 0.0027f, 0.0270f, 0.0395f, 0.0515f, 0.0239f, -0.0320f, -0.0743f, -0.0856f, -0.0786f,
            -0.0697f, -0.0316f, 0.0036f, 0.0229f, 0.0442f, 0.0642f, 0.0732f, 0.0835f, 0.0980f, 0.0658f, -0.0058f, -0.0637f, -0.0819f, -0.0716f,
            -0.0548f, 0.0059f, 0.0563f, 0.0714f, 0.0699f, 0.0677f, 0.0615f, 0.0762f, 0.0968f, 0.0794f, 0.0174f, -0.0536f, -0.0773f, -0.0640f,
            -0.0395f, 0.0327f, 0.0733f, 0.0613f, 0.0410f, 0.0232f, 0.0065f, 0.0415f, 0.0904f, 0.0969f, 0.0342f, -0.0462f, -0.0758f, -0.0639f,
            -0.0312f, 0.0428f, 0.0642f, 0.0329f, 0.0149f, -0.0046f, -0.0408f, 0.0131f, 0.0972f, 0.1255f, 0.0509f, -0.0382f, -0.0717f, -0.0705f,
            -0.0383f, 0.0210f, 0.0349f, 0.0109f, -0.0013f, -0.0143f, -0.0301f, 0.0178f, 0.0945f, 0.1259f, 0.0614f, -0.0281f, -0.0647f, -0.0733f,
            -0.0492f, -0.0140f, -0.0103f, -0.0209f, -0.0101f, 0.0043f, 0.0368f, 0.0722f, 0.1127f, 0.1242f, 0.0747f, -0.0075f, -0.0558f, -0.0739f,
            -0.0636f, -0.0525f, -0.0506f, -0.0446f, -0.0142f, 0.0220f, 0.0774f, 0.1044f, 0.1168f, 0.1173f, 0.0998f, 0.0320f, -0.0344f, -0.0673f,
            -0.0694f, -0.0701f, -0.0667f, -0.0532f, -0.0271f, 0.0067f, 0.0462f, 0.0646f, 0.0707f, 0.0858f, 0.1144f, 0.0710f, -0.0079f, -0.0564f,
            -0.0671f, -0.0684f, -0.0634f, -0.0552f, -0.0470f, -0.0283f, -0.0096f, -0.0049f, -0.0008f, 0.0475f, 0.1203f, 0.1002f, 0.0188f, -0.0438f,
            -0.0659f, -0.0642f, -0.0589f, -0.0534f, -0.0533f, -0.0488f, -0.0495f, -0.0558f, -0.0534f, 0.0117f, 0.1081f, 0.1115f, 0.0345f, -0.0367f,
            -0.0640f, -0.0572f, -0.0557f, -0.0534f, -0.0453f, -0.0428f, -0.0512f, -0.0588f, -0.0661f, -0.0329f, 0.0665f, 0.1194f, 0.0704f, -0.0239f,
            -0.0674f, -0.0622f, -0.0585f, -0.0452f, -0.0199f, -0.0103f, -0.0315f, -0.0540f, -0.0693f, -0.0360f, 0.0635f, 0.1229f, 0.1025f, -0.0081f,
            -0.0746f, -0.0705f, -0.0620f, -0.0382f, 0.0070f, 0.0325f, 0.0085f, 0.0020f, 0.0100f, 0.0504f, 0.1122f, 0.1179f, 0.0897f, -0.0094f,
            -0.0800f, -0.0747f, -0.0652f, -0.0424f, 0.0135f, 0.0606f, 0.0810f, 0.1018f, 0.1229f, 0.1350f, 0.1262f, 0.0790f, 0.0326f, -0.0243f,
            -0.0808f, -0.0743f, -0.0696f, -0.0547f, -0.0049f, 0.0511f, 0.1118f, 0.1226f, 0.1059f, 0.0869f, 0.0607f, 0.0180f, -0.0245f, -0.0522f,
            -0.0802f, -0.0739f, -0.0714f, -0.0635f, -0.0311f, 0.0044f, 0.0399f, 0.0415f, 0.0160f, -0.0094f, -0.0277f, -0.0491f, -0.0690f, -0.0815f
        ),
        floatArrayOf(
            -0.0932f, -0.0877f, -0.0847f, -0.0800f, -0.0588f, -0.0306f, -0.0111f, -0.0101f, -0.0355f, -0.0655f, -0.0880f, -0.0952f, -0.0805f, -0.0725f,
            -0.0820f, -0.0738f, -0.0620f, -0.0203f, 0.0267f, 0.0487f, 0.0450f, 0.0107f, -0.0347f, -0.0676f, -0.0836f, -0.0805f, -0.0631f, -0.0603f,
            -0.0784f, -0.0807f, -0.0486f, 0.0348f, 0.0943f, 0.0944f, 0.0657f, 0.0147f, -0.0344f, -0.0621f, -0.0705f, -0.0711f, -0.0597f, -0.0575f,
            -0.0739f, -0.0734f, -0.0392f, 0.0313f, 0.0854f, 0.0947f, 0.0838f, 0.0505f, -0.0096f, -0.0543f, -0.0677f, -0.0720f, -0.0603f, -0.0585f,
            -0.0675f, -0.0583f, -0.0195f, 0.0335f, 0.0674f, 0.0845f, 0.0965f, 0.0794f, 0.0079f, -0.0562f, -0.0670f, -0.0681f, -0.0670f, -0.0682f,
            -0.0602f, -0.0444f, -0.0058f, 0.0386f, 0.0502f, 0.0619f, 0.0946f, 0.0988f, 0.0360f, -0.0395f, -0.0603f, -0.0723f, -0.0799f, -0.0777f,
            -0.0484f, -0.0181f, 0.0163f, 0.0474f, 0.0290f, 0.0264f, 0.0827f, 0.1128f, 0.0706f, -0.0098f, -0.0441f, -0.0630f, -0.0786f, -0.0757f,
            -0.0479f, -0.0100f, 0.0256f, 0.0489f, 0.0110f, -0.0062f, 0.0629f, 0.1139f, 0.0938f, 0.0205f, -0.0215f, -0.0473f, -0.0713f, -0.0747f,
            -0.0471f, -0.0141f, 0.0129f, 0.0296f, 0.0176f, 0.0135f, 0.0597f, 0.1042f, 0.0997f, 0.0514f, 0.0071f, -0.0333f, -0.0727f, -0.0815f,
            -0.0313f, 0.0080f, 0.0233f, 0.0228f, 0.0147f, 0.0160f, 0.0495f, 0.0945f, 0.1092f, 0.0834f, 0.0404f, -0.0155f, -0.0648f, -0.0826f,
            -0.0173f, 0.0429f, 0.0621f, 0.0565f, 0.0483f, 0.0516f, 0.0691f, 0.0986f, 0.1130f, 0.0978f, 0.0615f, 0.0053f, -0.0472f, -0.0780f,
            -0.0230f, 0.0431f, 0.0796f, 0.0985f, 0.1076f, 0.1069f, 0.0937f, 0.0965f, 0.1036f, 0.0990f, 0.0763f, 0.0276f, -0.0320f, -0.0738f,
            -0.0459f, 0.0052f, 0.0546f, 0.0891f, 0.0859f, 0.0558f, 0.0500f, 0.0774f, 0.0880f, 0.0857f, 0.0845f, 0.0452f, -0.0165f, -0.0568f,
            -0.0627f, -0.0263f, 0.0162f, 0.0433f, 0.0335f, 0.0060f, 0.0161f, 0.0567f, 0.0767f, 0.0811f, 0.0911f, 0.0637f, 0.0045f, -0.0421f,
            -0.0722f, -0.0513f, -0.0303f, -0.0191f, -0.0220f, -0.0304f, -0.0117f, 0.0339f, 0.0687f, 0.0924f, 0.1073f, 0.0908f, 0.0505f, -0.0076f,
            -0.0772f, -0.0682f, -0.0632f, -0.0605f, -0.0549f, -0.0472f, -0.0324f, 0.0069f, 0.0605f, 0.1050f, 0.1160f, 0.0976f, 0.0661f, 0.0025f,
            -0.0809f, -0.0753f, -0.0723f, -0.0698f, -0.0697f, -0.0637f, -0.0431f, -0.0080f, 0.0410f, 0.0695f, 0.0512f, 0.0172f, -0.0054f, -0.0404f,
            -0.0801f, -0.0757f, -0.0740f, -0.0720f, -0.0705f, -0.0612f, -0.0505f, -0.0400f, -0.0230f, -0.0220f, -0.0402f, -0.0596f, -0.0673f, -0.0766f
        ),
        floatArrayOf(
            -0.1083f, -0.0981f, -0.0847f, -0.0437f, -0.0451f, -0.0446f, -0.0491f, -0.0489f, -0.0659f, -0.0772f, -0.0790f, -0.0808f, -0.0791f, -0.0804f,
            -0.0937f, -0.0802f, -0.0683f, -0.0360f, -0.0042f, 0.0234f, 0.0267f, 0.0284f, 0.0075f, -0.0170f, -0.0307f, -0.0407f, -0.0558f, -0.0708f,
            -0.0859f, -0.0753f, -0.0675f, -0.0324f, 0.0297f, 0.0633f, 0.0685f, 0.0723f, 0.0624f, 0.0526f, 0.0387f, 0.0159f, -0.0187f, -0.0491f,
            -0.0910f, -0.0869f, -0.0816f, -0.0315f, 0.0468f, 0.0592f, 0.0601f, 0.0607f, 0.0621f, 0.0740f, 0.0761f, 0.0611f, 0.0156f, -0.0370f,
            -0.0968f, -0.0948f, -0.0842f, -0.0204f, 0.0596f, 0.0562f, 0.0418f, 0.0302f, 0.0354f, 0.0483f, 0.0584f, 0.0605f, 0.0159f, -0.0532f,
            -0.0968f, -0.0913f, -0.0719f, -0.0067f, 0.0663f, 0.0611f, 0.0231f, -0.0075f, -0.0002f, 0.0158f, 0.0280f, 0.0388f, 0.0016f, -0.0708f,
            -0.0917f, -0.0828f, -0.0581f, -0.0003f, 0.0617f, 0.0603f, 0.0036f, -0.0452f, -0.0348f, -0.0110f, -0.0014f, 0.0075f, -0.0206f, -0.0741f,
            -0.0844f, -0.0727f, -0.0462f, 0.0157f, 0.0659f, 0.0523f, 0.0295f, -0.0073f, -0.0326f, -0.0434f, -0.0391f, -0.0282f, -0.0484f, -0.0699f,
            -0.0761f, -0.0532f, -0.0262f, 0.0212f, 0.0650f, 0.0749f, 0.0873f, 0.0747f, 0.0476f, 0.0028f, -0.0339f, -0.0510f, -0.0617f, -0.0675f,
            -0.0664f, -0.0491f, -0.0235f, 0.0108f, 0.0500f, 0.0750f, 0.0932f, 0.0878f, 0.0875f, 0.0705f, 0.0231f, -0.0136f, -0.0358f, -0.0677f,
            -0.0637f, -0.0427f, -0.0211f, -0.0090f, -0.0006f, 0.0051f, 0.0264f, 0.0611f, 0.1110f, 0.1144f, 0.0580f, -0.0022f, -0.0346f, -0.0728f,
            -0.0526f, -0.0172f, -0.0087f, -0.0357f, -0.0484f, -0.0391f, -0.0147f, 0.0342f, 0.1267f, 0.1485f, 0.0628f, -0.0192f, -0.0495f, -0.0712f,
            -0.0273f, 0.0578f, 0.0770f, 0.0133f, -0.0434f, -0.0573f, -0.0311f, 0.0315f, 0.1322f, 0.1523f, 0.0633f, -0.0228f, -0.0580f, -0.0776f,
            -0.0160f, 0.0763f, 0.0946f, 0.0315f, -0.0210f, -0.0435f, -0.0208f, 0.0355f, 0.1303f, 0.1451f, 0.0482f, -0.0397f, -0.0730f, -0.0855f,
            -0.0320f, 0.0623f, 0.1001f, 0.0726f, 0.0434f, 0.0152f, 0.0255f, 0.0693f, 0.1379f, 0.1338f, 0.0220f, -0.0590f, -0.0745f, -0.0783f,
            -0.0504f, 0.0252f, 0.0836f, 0.0988f, 0.1009f, 0.0925f, 0.0930f, 0.1073f, 0.1324f, 0.1068f, -0.0036f, -0.0741f, -0.0737f, -0.0685f,
            -0.0608f, -0.0313f, 0.0071f, 0.0461f, 0.0763f, 0.0902f, 0.0947f, 0.1039f, 0.1026f, 0.0682f, -0.0099f, -0.0686f, -0.0733f, -0.0595f,
            -0.0724f, -0.0591f, -0.0430f, -0.0303f, -0.0185f, -0.0073f, 0.0061f, 0.0245f, 0.0271f, 0.0124f, -0.0220f, -0.0624f, -0.0731f, -0.0556f
        ),
        floatArrayOf(
            -0.1010f, -0.1030f, -0.1011f, -0.0677f, -0.0364f, -0.0297f, -0.0487f, -0.0488f, -0.0538f, -0.0622f, -0.0766f, -0.0884f, -0.0959f, -0.0922f,
            -0.0952f, -0.0958f, -0.0906f, -0.0515f, -0.0087f, 0.0113f, 0.0114f, 0.0162f, 0.0063f, -0.0026f, -0.0209f, -0.0514f, -0.0742f, -0.0853f,
            -0.0899f, -0.0882f, -0.0798f, -0.0315f, 0.0216f, 0.0445f, 0.0466f, 0.0569f, 0.0535f, 0.0475f, 0.0326f, 0.0084f, -0.0261f, -0.0611f,
            -0.0913f, -0.0923f, -0.0728f, -0.0106f, 0.0473f, 0.0460f, 0.0271f, 0.0328f, 0.0477f, 0.0570f, 0.0586f, 0.0500f, 0.0137f, -0.0377f,
            -0.0950f, -0.0988f, -0.0634f, 0.0125f, 0.0707f, 0.0453f, 0.0039f, -0.0112f, -0.0103f, 0.0003f, 0.0324f, 0.0496f, 0.0230f, -0.0283f,
            -0.0960f, -0.0854f, -0.0426f, 0.0363f, 0.0886f, 0.0574f, 0.0263f, -0.0073f, -0.0356f, -0.0313f, 0.0076f, 0.0361f, 0.0192f, -0.0305f,
            -0.0949f, -0.0751f, -0.0195f, 0.0604f, 0.0872f, 0.0350f, 0.0289f, 0.0137f, -0.0199f, -0.0377f, -0.0296f, -0.0109f, -0.0164f, -0.0565f,
            -0.0808f, -0.0697f, -0.0023f, 0.0728f, 0.0937f, 0.0709f, 0.0624f, 0.0608f, 0.0669f, 0.0320f, -0.0216f, -0.0420f, -0.0498f, -0.0735f,
            -0.0760f, -0.0435f, 0.0272f, 0.0796f, 0.0835f, 0.0911f, 0.1189f, 0.1128f, 0.1021f, 0.0758f, 0.0159f, -0.0342f, -0.0604f, -0.0823f,
            -0.0692f, 0.0021f, 0.0672f, 0.0856f, 0.0543f, 0.0403f, 0.0773f, 0.1021f, 0.1113f, 0.1125f, 0.0646f, -0.0089f, -0.0635f, -0.0795f,
            -0.0544f, 0.0411f, 0.1037f, 0.0910f, 0.0196f, -0.0241f, -0.0229f, 0.0179f, 0.0808f, 0.1206f, 0.0847f, -0.0012f, -0.0670f, -0.0755f,
            -0.0353f, 0.0496f, 0.1145f, 0.0755f, 0.0020f, -0.0325f, -0.0593f, -0.0343f, 0.0436f, 0.1037f, 0.0663f, -0.0146f, -0.0726f, -0.0758f,
            -0.0158f, 0.0650f, 0.1148f, 0.0472f, -0.0060f, -0.0201f, -0.0410f, -0.0026f, 0.0657f, 0.0953f, 0.0435f, -0.0291f, -0.0698f, -0.0745f,
            -0.0027f, 0.0779f, 0.1056f, 0.0628f, 0.0454f, 0.0183f, -0.0097f, 0.0165f, 0.0823f, 0.0975f, 0.0249f, -0.0422f, -0.0669f, -0.0806f,
            -0.0101f, 0.0526f, 0.0755f, 0.0787f, 0.0892f, 0.0649f, 0.0437f, 0.0492f, 0.0982f, 0.0938f, 0.0037f, -0.0523f, -0.0680f, -0.0848f,
            -0.0428f, -0.0075f, 0.0272f, 0.0603f, 0.0890f, 0.0997f, 0.1012f, 0.1097f, 0.1152f, 0.0691f, -0.0202f, -0.0596f, -0.0730f, -0.0776f,
            -0.0695f, -0.0462f, -0.0215f, 0.0059f, 0.0358f, 0.0528f, 0.0579f, 0.0594f, 0.0500f, 0.0162f, -0.0373f, -0.0684f, -0.0814f, -0.0784f,
            -0.0939f, -0.0854f, -0.0784f, -0.0691f, -0.0547f, -0.0435f, -0.0402f, -0.0391f, -0.0403f, -0.0406f, -0.0554f, -0.0716f, -0.0898f, -0.0839f
        )
    )

    private fun topU(i: Int): Double {
        val x = if (i <= 6) 570.0 + 66.0 * (i - 1) else 1017.0 + 66.7 * (i - 7)
        return (x - REF_X0) / REF_W
    }

    private fun botU(j: Int): Double {
        val x = if (j <= 6) 546.0 + 70.75 * (j - 1) else 1018.0 + 71.8 * (j - 7)
        return (x - REF_X0) / REF_W
    }

    private fun isWood(c: Int): Boolean {
        val r = (c shr 16) and 255
        val g = (c shr 8) and 255
        val b = c and 255
        return r >= 90 && r - b >= 45 && g - b >= 12 && r >= g
    }

    // Finds the board rectangle from its warm wooden frame. Returns null if it does not look like a board.
    fun detectBox(px: IntArray, st: Int, w: Int, h: Int): Box? {
        val ya = (h * 0.3).toInt()
        val yb = (h * 0.7).toInt()
        val rows = (yb - ya) / 2
        if (rows <= 0) return null
        val colHits = IntArray(w)
        var y = ya
        while (y < yb) {
            val base = y * st
            var x = 0
            while (x < w) {
                if (isWood(px[base + x])) colHits[x]++
                x += 2
            }
            y += 2
        }
        var x0 = -1
        var x1 = -1
        var x = 0
        while (x < w) {
            if (colHits[x] * 2 > rows) {
                if (x0 < 0) x0 = x
                x1 = x
            }
            x += 2
        }
        if (x0 < 0 || x1 - x0 < 50) return null
        val xa = x0 + (x1 - x0) / 4
        val xb = x1 - (x1 - x0) / 4
        var top = -1
        var bottom = -1
        var yy = 0
        while (yy < h) {
            val base = yy * st
            var cnt = 0
            var total = 0
            var xx = xa
            while (xx <= xb) {
                if (isWood(px[base + xx])) cnt++
                total++
                xx += 4
            }
            if (total > 0 && cnt * 2 > total) {
                if (top < 0) top = yy
                bottom = yy
            }
            yy += 2
        }
        if (top < 0 || bottom <= top) return null
        val bw = x1 - x0
        val bh = bottom - top
        if (bw * 10 < bh * 11 || bw * 10 > bh * 15) return null
        if (bh * 2 < h) return null
        return Box(x0, top, bw, bh)
    }

    // Colour of the checker covering a screen point: 1 white, 2 black, 0 none (3x3 mean).
    private fun classAt(px: IntArray, st: Int, w: Int, h: Int, fx: Double, fy: Double): Int {
        val cx = Math.round(fx).toInt()
        val cy = Math.round(fy).toInt()
        if (cx < 1 || cy < 1 || cx >= w - 1 || cy >= h - 1) return 0
        var sr = 0
        var sg = 0
        var sb = 0
        for (dy in -1..1) {
            for (dx in -1..1) {
                val c = px[(cy + dy) * st + (cx + dx)]
                sr += (c shr 16) and 255
                sg += (c shr 8) and 255
                sb += c and 255
            }
        }
        val r = sr / 9
        val g = sg / 9
        val b = sb / 9
        val mx = maxOf(r, maxOf(g, b))
        val mn = minOf(r, minOf(g, b))
        if (mn > 165 && mx - mn < 40) return 1
        if (mx < 125 && mx - mn < 30) return 2
        return 0
    }

    // Counts the checkers stacked from the base of one point. Returns [colour, count].
    private fun countStack(px: IntArray, st: Int, w: Int, h: Int, box: Box, u: Double, v0: Double, dv: Double): IntArray {
        var col = 0
        var n = 0
        for (i in 0 until 8) {
            val fx = box.x0 + u * box.bw
            val fy = box.y0 + (v0 + i * dv) * box.bh
            val c = classAt(px, st, w, h, fx, fy)
            if (c == 0) break
            if (col == 0) col = c
            if (c != col) break
            n++
        }
        return intArrayOf(col, n)
    }

    private fun isGold(c: Int): Boolean {
        val r = (c shr 16) and 255
        val g = (c shr 8) and 255
        val b = c and 255
        return r >= 230 && g >= 225 && g - b >= 70
    }

    private fun yellow(c: Int): Float {
        val r = (c shr 16) and 255
        val g = (c shr 8) and 255
        val b = c and 255
        val v = (if (r < g) r else g) - b
        return if (v < 0) 0f else if (v > 255) 255f else v.toFloat()
    }

    // Area-average resize (like INTER_AREA).
    private fun areaResize(src: FloatArray, sw: Int, sh: Int, dw: Int, dh: Int): FloatArray {
        val out = FloatArray(dw * dh)
        val scaleX = sw.toDouble() / dw.toDouble()
        val scaleY = sh.toDouble() / dh.toDouble()
        for (ty in 0 until dh) {
            val y0 = ty * scaleY
            val y1 = (ty + 1) * scaleY
            for (tx in 0 until dw) {
                val x0 = tx * scaleX
                val x1 = (tx + 1) * scaleX
                var acc = 0.0
                var wsum = 0.0
                var sy = Math.floor(y0).toInt()
                while (sy < sh && sy.toDouble() < y1) {
                    val oy = Math.min(y1, sy + 1.0) - Math.max(y0, sy.toDouble())
                    var sx = Math.floor(x0).toInt()
                    while (sx < sw && sx.toDouble() < x1) {
                        val ox = Math.min(x1, sx + 1.0) - Math.max(x0, sx.toDouble())
                        val wgt = oy * ox
                        acc += wgt * src[sy * sw + sx]
                        wsum += wgt
                        sx++
                    }
                    sy++
                }
                out[ty * dw + tx] = if (wsum > 0.0) (acc / wsum).toFloat() else 0f
            }
        }
        return out
    }

    // Reads the two dice (red dice with gold digits). Returns sorted values or null.
    fun readDice(px: IntArray, st: Int, box: Box): IntArray? {
        val bw = box.bw
        val bh = box.bh
        val n = bw * bh
        val mask = BooleanArray(n)
        for (yy in 0 until bh) {
            val base = (box.y0 + yy) * st + box.x0
            for (xx in 0 until bw) {
                mask[yy * bw + xx] = isGold(px[base + xx])
            }
        }
        val seen = BooleanArray(n)
        val queue = IntArray(n)
        val sc = bh / 843.0
        val minArea = 150.0 * sc * sc
        val glyphs = ArrayList<IntArray>()
        for (start in 0 until n) {
            if (!mask[start] || seen[start]) continue
            var head = 0
            var tail = 0
            queue[tail] = start
            tail++
            seen[start] = true
            var minX = bw
            var maxX = -1
            var minY = bh
            var maxY = -1
            var area = 0
            while (head < tail) {
                val cur = queue[head]
                head++
                val cx = cur % bw
                val cy = cur / bw
                area++
                if (cx < minX) minX = cx
                if (cx > maxX) maxX = cx
                if (cy < minY) minY = cy
                if (cy > maxY) maxY = cy
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val nx = cx + dx
                        val ny = cy + dy
                        if (nx < 0 || ny < 0 || nx >= bw || ny >= bh) continue
                        val ni = ny * bw + nx
                        if (mask[ni] && !seen[ni]) {
                            seen[ni] = true
                            queue[tail] = ni
                            tail++
                        }
                    }
                }
            }
            val gw = maxX - minX + 1
            val gh = maxY - minY + 1
            if (area.toDouble() < minArea) continue
            if (gh.toDouble() < 0.026 * bh || gh.toDouble() > 0.047 * bh) continue
            if (gw.toDouble() < 0.009 * bw || gw.toDouble() > 0.028 * bw) continue
            glyphs.add(intArrayOf(minX, minY, gw, gh))
        }
        if (glyphs.size != 2) return null
        val vals = IntArray(2)
        for (k in 0 until 2) {
            val g = glyphs[k]
            val gw = g[2]
            val gh = g[3]
            if (gw.toDouble() / gh.toDouble() <= 0.6) {
                vals[k] = 1
                continue
            }
            val sw = gw + 6
            val sh = gh + 6
            val src = FloatArray(sw * sh)
            val ox = box.x0 + g[0] - 3
            val oy = box.y0 + g[1] - 3
            for (yy in 0 until sh) {
                for (xx in 0 until sw) {
                    src[yy * sw + xx] = yellow(px[(oy + yy) * st + (ox + xx)])
                }
            }
            val f = areaResize(src, sw, sh, 14, 18)
            var mean = 0.0
            for (v in f) mean += v.toDouble()
            mean = mean / f.size.toDouble()
            var nn = 0.0
            for (i in f.indices) {
                val c = f[i].toDouble() - mean
                f[i] = c.toFloat()
                nn += c * c
            }
            val inv = 1.0 / (Math.sqrt(nn) + 1e-6)
            for (i in f.indices) f[i] = (f[i] * inv).toFloat()
            var best = 1
            var bestScore = -1e9
            for (d in 1..6) {
                val t = TPL[d - 1]
                var s = 0.0
                for (i in 0 until 252) s += (f[i] * t[i]).toDouble()
                if (s > bestScore) {
                    bestScore = s
                    best = d
                }
            }
            vals[k] = best
        }
        vals.sort()
        return vals
    }

    // Dice with white faces and black pips (the other table skin). A die is a white face
    // (about 30-80 px) holding 1..6 small dark round pips. Checkers have no pips, so they are skipped.
    fun readWhiteDice(px: IntArray, st: Int, box: Box): IntArray? {
        val bw = box.bw
        val bh = box.bh
        val sc = bh / 843.0
        val white = BooleanArray(bw * bh)
        val dark = BooleanArray(bw * bh)
        for (y in 0 until bh) {
            for (x in 0 until bw) {
                val p = px[(box.y0 + y) * st + (box.x0 + x)]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val mx = Math.max(r, Math.max(g, b))
                val mn = Math.min(r, Math.min(g, b))
                white[y * bw + x] = mn >= 170 && mx - mn <= 50
                dark[y * bw + x] = mx < 110
            }
        }
        val cands = ArrayList<IntArray>()
        for (f in labelBoxes(white, bw, bh)) {
            val fw = f[2] - f[0] + 1
            val fh = f[3] - f[1] + 1
            if (fw < 30 * sc || fw > 80 * sc || fh < 30 * sc || fh > 80 * sc) continue
            val ratio = fw.toDouble() / fh.toDouble()
            if (ratio < 0.7 || ratio > 1.4) continue
            if (f[4].toDouble() < 0.5 * fw * fh) continue
            val ix = (0.14 * fw).toInt()
            val iy = (0.14 * fh).toInt()
            val pips = countPips(dark, bw, f[0] + ix, f[1] + iy, f[2] - ix, f[3] - iy, sc)
            if (pips in 1..6) cands.add(intArrayOf(pips, f[4]))
        }
        if (cands.size < 2) return null
        cands.sortByDescending { it[1] }
        val d = intArrayOf(cands[0][0], cands[1][0])
        d.sort()
        return d
    }

    // Number of dark round pips inside one die face (inclusive bounds x0..x1, y0..y1).
    private fun countPips(dark: BooleanArray, w: Int, x0: Int, y0: Int, x1: Int, y1: Int, sc: Double): Int {
        val fw = x1 - x0 + 1
        val fh = y1 - y0 + 1
        if (fw < 3 || fh < 3) return 0
        val sub = BooleanArray(fw * fh)
        for (y in 0 until fh) {
            for (x in 0 until fw) {
                sub[y * fw + x] = dark[(y0 + y) * w + (x0 + x)]
            }
        }
        var n = 0
        for (bl in labelBoxes(sub, fw, fh)) {
            val bw2 = bl[2] - bl[0] + 1
            val bh2 = bl[3] - bl[1] + 1
            val a = bl[4]
            if (a < 15 * sc * sc || a > 110 * sc * sc) continue
            if (bw2 < 4 * sc || bw2 > 14 * sc || bh2 < 4 * sc || bh2 > 14 * sc) continue
            val ar = bw2.toDouble() / bh2.toDouble()
            if (ar < 0.5 || ar > 2.0) continue
            if (a.toDouble() < 0.5 * bw2 * bh2) continue
            n++
        }
        return n
    }

    // 8-connected components of a mask. Each result is [minX, minY, maxX, maxY, area].
    private fun labelBoxes(mask: BooleanArray, w: Int, h: Int): List<IntArray> {
        val n = w * h
        val seen = BooleanArray(n)
        val queue = IntArray(n)
        val out = ArrayList<IntArray>()
        for (start in 0 until n) {
            if (!mask[start] || seen[start]) continue
            var head = 0
            var tail = 0
            queue[tail] = start
            tail++
            seen[start] = true
            var minX = w
            var maxX = -1
            var minY = h
            var maxY = -1
            var area = 0
            while (head < tail) {
                val cur = queue[head]
                head++
                val cx = cur % w
                val cy = cur / w
                area++
                if (cx < minX) minX = cx
                if (cx > maxX) maxX = cx
                if (cy < minY) minY = cy
                if (cy > maxY) maxY = cy
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val nx = cx + dx
                        val ny = cy + dy
                        if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                        val ni = ny * w + nx
                        if (mask[ni] && !seen[ni]) {
                            seen[ni] = true
                            queue[tail] = ni
                            tail++
                        }
                    }
                }
            }
            out.add(intArrayOf(minX, minY, maxX, maxY, area))
        }
        return out
    }

    // Reads the whole screen: board checkers and dice. Returns null if no board is visible.
    fun read(px: IntArray, st: Int, w: Int, h: Int): Reading? {
        val box = detectBox(px, st, w, h) ?: return null
        val col = IntArray(24)
        val cnt = IntArray(24)
        for (i in 1..12) {
            val r = countStack(px, st, w, h, box, topU(i), TOP_V0, TOP_DV)
            col[i - 1] = r[0]
            cnt[i - 1] = r[1]
        }
        for (j in 1..12) {
            val r = countStack(px, st, w, h, box, botU(j), BOT_V0, BOT_DV)
            col[11 + j] = r[0]
            cnt[11 + j] = r[1]
        }
        val dice = readDice(px, st, box) ?: readWhiteDice(px, st, box)
        return Reading(box, col, cnt, dice)
    }

    // me: 1 = my checkers are white (I sit at the bottom), 2 = black (I sit at the top).
    // Returns [my frame, opponent frame] in the engine's layout.
    fun toFrames(me: Int, col: IntArray, cnt: IntArray): Array<IntArray> {
        val mine = IntArray(26)
        val opp = IntArray(26)
        for (k in 0 until 24) {
            if (cnt[k] <= 0 || col[k] == 0) continue
            val top = k < 12
            val i = if (top) k + 1 else k - 11
            val pw = if (top) 12 + i else 13 - i
            val idx = if (me == 1) pw else 25 - pw
            if (col[k] == me) {
                mine[idx] += cnt[k]
            } else {
                opp[idx] += cnt[k]
            }
        }
        return arrayOf(mine, opp)
    }

    // Screen position (x, y) of an engine point index. 0 = bear-off tray, 25 = bar.
    fun screenPoint(me: Int, idx: Int, box: Box): FloatArray {
        val fx: Double
        val fy: Double
        if (idx == 0) {
            fx = box.x0 + box.bw * 0.95
            fy = if (me == 1) box.y0 + box.bh * 0.78 else box.y0 + box.bh * 0.22
        } else if (idx == 25) {
            fx = box.x0 + box.bw * 0.5
            fy = box.y0 + box.bh * 0.5
        } else {
            val pw = if (me == 1) idx else 25 - idx
            if (pw >= 13) {
                val i = pw - 12
                fx = box.x0 + topU(i) * box.bw
                fy = box.y0 + (TOP_V0 + 2.0 * TOP_DV) * box.bh
            } else {
                val j = 13 - pw
                fx = box.x0 + botU(j) * box.bw
                fy = box.y0 + (BOT_V0 + 2.0 * BOT_DV) * box.bh
            }
        }
        return floatArrayOf(fx.toFloat(), fy.toFloat())
    }

    // Centre of stack slot k of an engine point (k = 0 is the slot next to the board edge).
    private fun slotPoint(me: Int, idx: Int, k: Int, box: Box): FloatArray {
        if (idx == 0 || idx == 25) return screenPoint(me, idx, box)
        val pw = if (me == 1) idx else 25 - idx
        val fx: Double
        val fy: Double
        if (pw >= 13) {
            fx = box.x0 + topU(pw - 12) * box.bw
            fy = box.y0 + (TOP_V0 + k * TOP_DV) * box.bh
        } else {
            fx = box.x0 + botU(13 - pw) * box.bw
            fy = box.y0 + (BOT_V0 + k * BOT_DV) * box.bh
        }
        return floatArrayOf(fx.toFloat(), fy.toFloat())
    }

    // An arrow that points at p. It starts on the middle side of the board, so it does not cover the stack.
    private fun pointArrow(p: FloatArray, box: Box, flag: Float, out: ArrayList<FloatArray>) {
        val u = box.bh / REF_H
        val py = p[1].toDouble()
        val mid = box.y0 + box.bh * 0.5
        val dir = if (py < mid) 1.0 else -1.0
        val tail = (py + dir * 110.0 * u).toFloat()
        val head = (py + dir * 30.0 * u).toFloat()
        out.add(floatArrayOf(p[0], tail, p[0], head, flag))
    }

    // Two arrows per move of the best turn, in playing order:
    // flag 1 (yellow) = the checker that moves (the outer one of its stack),
    // flag 0 (red) = the point where that checker lands.
    fun buildArrows(steps: List<IntArray>, mine: IntArray, opp: IntArray, me: Int, box: Box): ArrayList<FloatArray> {
        val out = ArrayList<FloatArray>()
        val wm = mine.copyOf()
        val wo = opp.copyOf()
        for (st in steps) {
            val s = st[0]
            val t = st[1]
            val kS = if (s == 25) 0 else (wm[s] + wo[s] - 1).coerceIn(0, 7)
            pointArrow(slotPoint(me, s, kS, box), box, 1f, out)
            // a single opponent checker that is hit leaves the point, so my checker lands on the first slot
            val kT = if (t == 0 || wo[t] == 1) 0 else (wm[t] + wo[t]).coerceIn(0, 7)
            pointArrow(slotPoint(me, t, kT, box), box, 0f, out)
            Bg.applyStep(wm, wo, s, t)
        }
        return out
    }
}
