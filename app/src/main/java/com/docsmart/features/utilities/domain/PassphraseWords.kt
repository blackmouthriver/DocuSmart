package com.docsmart.features.utilities.domain

/**
 * Palabras de la frase de contraseña (las mismas listas que la web): comunes, sin tildes ni eñes, de 3 a 9 letras
 * y sin repetir. Español para es, ca y eu; inglés para el resto de idiomas.
 */
object PassphraseWords {
    // Va primero: las listas de abajo la usan al inicializarse.
    private val WHITESPACE = Regex("\\s+")
    private val SPANISH_LANGUAGES = setOf("es", "ca", "eu")

    val SPANISH: List<String> =
        """
        abanico abeja abierto abismo abogado abrazo abrigo abril abuelo aceite acera acero acertijo
        acordeon actriz acuerdo adorno aduana afecto agenda agosto agua aguacate aguila agujero ahorro
        aire ajedrez ajonjoli alambique alambre alba albahaca albergue alcachofa alcalde alcancia aldea
        alegre alerce aleta alfombra algodon alivio alma almacen almeja almendra almohada alpaca alpino
        altar altura alubia alumno amable amapola amarillo ambar amigo amistad amuleto anchoa ancla
        anclaje andamio anfibio anguila anillo animal antena antifaz antorcha anzuelo apio aplauso arado
        arandano arbol arbusto arcilla arco arcoiris ardilla arena armadura armario aroma arpa arpon
        arquero arreglo arroyo arroz artista asado asiento asombro astilla astro atajo atardecer atleta
        atril atun aullido aurora avena aventura avestruz avion avispa ayuda azada azafran azotea azucar
        azul bahia baile balanza balcon ballena balsa bambu banco banda bandera banquete barandal
        barbacoa barco barniz barranco barril barro bastidor bastion baston basura batalla batea batido
        batuta baul bebida bellota beso bicicleta bigote billete bisagra bisonte bitacora bizcocho
        blanco bloque boca bocadillo bocina bodega bola bolero boleto bolillo bolsa bombero bombilla
        bonito bonsai borde borrego bosque bota botella botica boton boveda bramido brazo brillo brisa
        brocha broche brujula bruma bucanero buceo bucle bufalo bufanda buho bulevar burbuja burro buzon
        caballo cabana cabello cabra cacao cactus cadena cadete cafe cafetal caja cajon calabaza
        calabozo calcetin caldero caldo calle calma calor cama camaleon camaron camello camino camisa
        campana campeon campesino campo canal canario canasta cancha candado canela cangrejo canica
        canoa canoro cantante cantaro capilla capitan capricho capullo caracol caracola caramelo
        caravana carbon cardenal cardumen carey carga carisma carnaval carpeta carrera carruaje carta
        cartero casa cascabel cascada casco casero castana castillo castor catalejo cazuela cebolla
        cebra cedro ceja celeste cena cepillo cerdo cerebro cereza cerro cerrojo cesta chaleco chaqueta
        charco chicharo chimenea chispa chocolate cielo ciervo cigarra cine cinta cintura cinturon circo
        ciruela cisne ciudad clarinete clave clavel clima cobija cobre cocina coco cocodrilo codo
        codorniz cofradia cofre cohete cojin colibri colina collar colmena color columna comarca comedor
        cometa cometido comida compas concha condor conejo copa coral corazon corcel cordero cornisa
        corona corral corteza cosecha cosmos costa coyote crater crayon crema cristal cuaderno cuadro
        cuarto cuarzo cubo cuchara cuento cuerda cuervo cueva cumbre cuna dado dama danza dardo debate
        dedal dedo delantal delfin desfile desierto despertar destino dia diadema diamante dibujo diente
        dintel disco divino doctor dolar domingo domino donante doncella dorado dragon ducha dulce duna
        durango durazno eclipse eco edificio elefante elegante elote emblema embudo emperador encaje
        encina energia enero enigma ensalada entrada equipo escalera escarcha escoba escudo esfera
        espejo espiga espiral esponja espuma establo estadio estanque estatua estrecho estrella estribo
        estufa etapa etiqueta exito fabrica faisan fajo fanal fardo farmacia faro farol farolillo fauna
        favor febrero feliz feria fideo fiel fieltro fiesta figura filtro firma flamenco flauta flecha
        flor florero flotador foca fogata fogon fondo forastero forma fortuna foto fragua frazada fresa
        frijol frondoso frontera fruta fuego fuente furgon futbol gacela gafas galaxia galeon galleta
        gallina gallo ganso garaje garbanzo garra garza gato gaucho gaviota gema gemelo genio gigante
        girasol girasoles glaciar gladiolo globo gloria gorila gorra gota granada granizo granja grano
        grillo grito grulla gruta guante guayaba guisante guitarra gusano habano hacha hada halago
        halcon halito hamaca harina hechizo helado helecho herencia hermandad hermano heroe hidalgo
        hielo hierba hierro higo hilo hipico historia hogar hoguera hoja hongo horario horizonte hormiga
        hornero horno hortensia hotel huerto hueso huevo humo huracan idea iglesia iglu iguana imagen
        iman impulso incienso indice ingenio insecto invierno isla jabali jabon jacinto jaguar jamaica
        jamon jardin jarra jarron jaula jazmin jefe jengibre jilguero jinete jirafa jornada joya jubilo
        juego jueves juglar jugo juguete julio jungla junio juventud kayak kilo kiosco koala labio
        ladrillo lagartija lagarto lago lamina lampara lana lancha langosta lanza lapiz largo lata
        latido laurel lava lavanda lazo leche lechuga lechuza legado lemur lentejas leon letra libelula
        libro licuado lienzo liga lima limon linaje lince lingote linterna lirio lista llama llanura
        llave llavero lluvia lobezno lobo loro lucerna lucero luna lunes lupa macaco madera madre
        maestro magia maiz maleta mamut manantial mandarina mandil mango mani maniqui manta mantel
        manzana mapa mar maraca marea margarita marinero mariposa mariscal marmol marte martes martillo
        masa mascara mascota matorral mayo mazapan mazorca mecedora medalla medusa mejillon melodia
        melon membrillo menta mercado mercurio mesa meseta meta metro miel milagro mimo mina minuto
        mirada mirador mirlo mochila mojito molde molino molusco monarca moneda mono montana mora morsa
        mosaico mostaza mostrador motor mueble muelle mundo murmullo museo musica nacion naranja naranjo
        nariz natilla navaja nave navidad neblina nectar nenufar nevada nido niebla nieve noble noche
        nogal nogales nomada norte nota novela nube nuez nutria oasis obra ocaso oceano ocelote octubre
        oeste oficina ojal ojo ola oleaje oliva olivo olla ombligo onda opera orca orden oreja orfebre
        orilla oro orquesta orquidea oruga oso ostra otono oveja pabellon padre pagina paisaje pajar
        pajarita pajaro palabra palacio paleta palma palmera paloma palomita pan panal panda pandero
        pandilla panel pantalla pantano pantera papagayo papalote papaya papel paraguas parcela parque
        pasaje pasillo pasta pastel pastor patata patineta patio pato pavo payaso pecera pedal pegaso
        peine pelicano pelota peluche penacho pepino pepita pera perdiz peregrino pergamino perla perro
        pescado petalo pez piano pichon pico pie piedra pijama pilar pimienta pimiento pincel pinguino
        pino pinta pinza piragua pirata pirueta piscina pistacho pitaya pizarra placa planeta planicie
        planta plata platano plato playa plaza pluma plumaje poema polen pollo poncho porcelana porton
        posada postal postre potro pozo pradera prado premio primo puente puerta pulpo pulsera puma
        punto queso quetzal quimera quinta quiosco rabano radio raiz rama rana rancho rastro raton rayo
        rebano receta red refran refugio regalo regla reina relampago reloj remanso remo remolino reno
        reptil respuesta retrato rey ribera rincon rio risa roble roca rocio rodaja rodilla rojo romance
        romero rosa rubi rueda ruido ruta sabado sabana sabio sabor sal salero salmon salsa salto salud
        sandalia sandia sapo sardina sardinel sarten satelite sauce sauna selva semaforo semana semilla
        sendero sereno serpiente seta silbato silla simbolo sinfonia sirena sobre sofa sol soldado
        sombra sombrero sonido sopa sorpresa sotano sotavento suelo sueno suerte susurro tabla tablero
        tablon taco talento taller tamal tamarindo tambor tango tapete tapir tapiz tarde tarea tarjeta
        taza teatro techo teclado tejado tejido tejon telar telon tempo tenedor ternera terraza tesoro
        tetera tiburon tiempo tienda tierra tigre tijera timbre timon tinta tintero tio tiza toalla
        tobillo tobogan tomate tomillo topacio tormenta toro toronja torre torrente tortuga tostada
        trabajo tractor trapecio trebol trigal trigo trinchera trineo trompeta tronco trono tropel
        trucha tucan tulipan tunel turquesa ukelele uniforme universo urna uva vaca vagon vainilla
        valija valle vapor vaquero vaso vela velero veleta venado vencejo vendaval ventana ventarron
        verano verbena verde vereda vergel vestido viaje viento viernes vinagre violeta violin visita
        vitral vivero volcan voz vuelo yate yegua yema yogur yoyo yuca yunque zafiro zagal zanahoria
        zapato zarpa zarza zebra zenit zorro zorzal zumo
        """.trimIndent().split(WHITESPACE).filter {
            it.isNotEmpty()
        }

    val ENGLISH: List<String> =
        """
        abbey acorn acre acrobat actor adage admiral adobe advice aerial agent airport aisle alarm album
        alcove alder algae alibi alley alloy almond alpaca alpine amber amulet anchor angel angle ankh
        ankle answer anthem antler anvil apex apollo apple apricot april apron aquarium aquifer arbor
        arcade arch archer arctic arena argon armada armchair armor aroma arrow artist ascent ash aspen
        asteroid atlas atom attic auburn august aurora autumn avalanche avenue aviary avocado award axis
        axle backpack bacon badge badger badlands bagel baker bakery balance balcony ballad balloon
        ballot balsa bamboo banana bandit banjo banner bard barley barn barnacle baron barrel basalt
        basin basket bassoon batch bathtub baton bay bazaar beacon beagle beak beam bean beard beaver
        bedrock beech beehive beetle bell bellow belt bench beret berry bevel bicycle billow bingo birch
        birdie biscuit bison bistro blade blanket blaze blender blimp blizzard blossom blue blueprint
        bluff board boat bobcat bobsled bolt bonfire bongo bonnet bonsai bookmark boomerang booth border
        bottle boulder bounty bouquet bowl bracelet branch brass brave bread breeze brick bridge brine
        bronze brook broom brownie bruin bubble bucket buckeye buckle budget buffalo buffet bugle
        bulldog bundle bunker burlap burrow bushel butter butterfly button buzzard bypass cabbage cabin
        cable caboose cactus cadence cadet cafe cairn calendar calico calypso camel cameo camera camp
        campus canal canary candle candy canoe canopy canvas canyon cape capsule captain caramel caravan
        carbon cardinal cargo carnival carpet carrot cartoon cashew cashmere casino castle catalog
        catfish cathedral cattle cauldron cavern cedar celery cellar cello cement census cereal chalet
        chalk chamber channel chapel charcoal chariot charm cheddar cheetah cherry chess chestnut chief
        chili chimney chipmunk chisel chorus chrome cider cinder cinema cinnamon circle circus citadel
        citrus clam clarinet clay cliff climate clipper cloak clock cloud clover coach coast cobalt
        cobble cobra cockpit cocoa coconut codex coffee coil collar colony column comet comma compass
        compost concert condor cone cookbook cookie copper coral cornet cornfield corridor cosmos
        cottage cotton couch cougar country coyote crab cradle crane crater crayon cream creek crest
        cricket crochet crocodile crossbow crown crumb crust crystal cube cuckoo cupboard cupcake curry
        curtain cushion cutlass cycle cypress dagger dairy daisy damsel dancer dandelion dart dashboard
        dawn decade decoy deer delta denim desert design desk dew dial diamond diary diesel dingo dinner
        diploma ditch dock dolphin dolphins domain dome domino donkey doodle door doorbell dorm dough
        dove dragnet dragon dragonfly drawer dream drift drizzle drone drum duckling duffel dugout
        dumpling dune dust dynamo eagle earring earth easel echo eclipse eel eggplant elbow elder
        elephant elevator elk elm ember emblem emerald empire emu enamel engine envoy epic equator
        ermine escape estate estuary ether evening exam exhibit expo fable fabric facet fairway fajita
        falafel falcon farmer feather fence fender fern ferret ferry festival fiber fiddle field fig
        figure finale finch firefly fireworks fjord flag flagpole flame flamingo flannel flash flask
        flatbread fleece fleet flicker flint floss flounder flute foam focus fondue football forest
        forge fork fortress fossil fountain fox frame freckle fresco friday frigate frog frost fruit
        fudge funnel fuse gable gadget galaxy galleon gallery galley gander garden gargoyle garland
        garlic garnet gate gauze gazelle gecko gem geyser gherkin giant ginger gingham giraffe glacier
        glade glass glider glimmer globe glove goat goblet goblin goggles gold gondola goose gopher
        gorge gorilla gospel gourd grain granite granola grape grass gravel gravity gravy grid griffin
        grizzly grotto grove guitar gull gumbo gust gypsum habit haiku halo hamlet hammer hammock
        hamster handbell hangar harbor harmonica harness harp harvest hatch hatchet haven hawk hay hazel
        headland heart hearth heather hedge hedgehog helium helix helmet herb hermit heron hickory
        highway hill hinge hippo hive hockey holly honey hood hoof hook hopscotch horizon hornet horse
        hostel hotel hound hummus hunter hurricane husk hut hydrant iceberg icicle icon idea igloo
        igneous iguana index indigo inkwell inlet iris iron island ivory ivy jacket jade jaguar jam
        jasmine javelin jeep jelly jellyfish jersey jetty jewel jigsaw jockey jogger joker journal
        journey jubilee juggler july jumbo june jungle juniper jute kale kangaroo kayak kelp kernel
        kettle keyboard keystone kilt kingdom kiosk kitchen kite kitten kiwi knapsack knight knot koala
        label lace lacrosse ladder ladybug lagoon lake lamb lantern lapel laptop larch lark laser lasso
        latch lattice lava lawn leaf ledge legend lemon lemonade lemur lentil leopard letter lever
        lichen lilac lily lilypad lime limerick limestone linden lindy linen lion lizard llama lobby
        lobster locket locust lodge loft lollipop loom lotion lotus lumber lunar lute lynx macaw
        mackerel madrigal magnet magnolia mallard mammoth mandolin mango manor mantle maple marathon
        marble march marigold marina market marlin marrow marsh mascot mason matrix mayor meadow medal
        meerkat melody melon mercury mesa meteor mica midnight milkshake mill minnow minstrel mint
        mirage mirror mist mitten moat mocha molar monarch monday monkey monsoon moonlight moose morning
        mortar mosaic moss motel motor mountain muffin mule mural museum mushroom musket mustard nacho
        napkin nebula nectar needle nest newt nickel night nightfall nomad noodle nook north notebook
        nova novel nugget nutmeg nutshell oak oar oasis oatmeal oboe ocean ocelot october octopus ogre
        olive omelet onion onyx opal opera oracle orange orbit orca orchard orchestra orchid organ
        ostrich otter outpost oval owl oxide oyster paddle pagoda paisley palace palm pancake panda
        panther pantry papaya paper parade parcel parka parrot parsley pasta pastry pasture path patio
        peach peacock peanut pearl pebble pecan pelican pencil pendant penguin pennant pepper perch
        petal pewter pheasant piano piccolo pickle pier pigeon pilgrim pillow pilot pine pinecone
        pinnacle pinwheel pirate pistachio pitcher pixel planet plateau platypus plaza pliers plum plume
        pocket poem polar pollen pond pony poplar poppy porch porcupine portal portrait possum potato
        pouch prairie prawn pretzel prism puddle pueblo pulley puma pumpkin puppet puzzle pylon quail
        quarry quartz quasar quest quiche quiet quill quilt quiver quokka rabbit raccoon radar radiant
        radio radish raft rafter rain rainbow raisin rampart ranch rapids raspberry rattle raven realm
        recital redwood reef reindeer relay relic remedy reptile resin retina rhythm ribbon ridge rink
        river riverbank robin rocket rodeo roof roost rooster rose rowboat ruby rudder rugby rumba
        runway rye saddle safari saffron sage sail sailboat salmon salsa salt sampan sandal sandbox
        sapphire sardine sash satchel satin saturn savanna scallop scarecrow scarf scepter school scone
        scooter scroll seashell season seed sequoia sextant shadow shamrock shark shelf shell sherbet
        shield shingle shrimp sienna silver siren sketch skiff skillet sky skyline slate sled sleigh
        slope sloth smoothie snail snow snowflake socket sofa solar sombrero sonnet sorbet south spade
        sparrow spatula sphinx spice spider spinach spindle spiral sponge spool spring spruce spur
        squash squid stable stadium stallion staple star starfish statue steeple stem stingray stirrup
        stone stork storm stream strudel summit sunday sundial sunflower sunset swamp swan sweater
        sycamore syrup table tablet taco talon tamale tango tapir tartan tassel tavern teacup teapot
        telescope tent terrace thatch thicket thimble thistle throne thunder thyme tiara ticket tide
        tiger timber tinsel toast toboggan toffee tomato topaz torch tortilla totem toucan tower tractor
        trail train treasure trellis tribe trident trolley trout truffle trumpet tugboat tulip tundra
        tunnel turkey turnip turtle tuxedo twig twilight ukulele umbrella unicorn uniform unity upland
        urban utopia valley valve vanilla vapor vault velvet venus veranda verse vessel vest viaduct
        viking villa vine violet violin vista volcano vortex voyage vulture wafer waffle wagon walkman
        walkway walnut walrus wander warbler warren wasp water waterfall wave wax weasel weaver wedge
        whale wheat wheel whisker whistle wick wigwam willow windmill window winter wisp wizard wolf
        wombat wonder world wren yacht yak yarn yellow yodel yogurt yolk yonder zebra zenith zephyr zest
        zinc zipper zodiac
        """.trimIndent().split(WHITESPACE).filter {
            it.isNotEmpty()
        }

    fun forLanguage(language: String): List<String> = if (language in SPANISH_LANGUAGES) SPANISH else ENGLISH
}
